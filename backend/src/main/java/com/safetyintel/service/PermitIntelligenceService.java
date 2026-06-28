package com.safetyintel.service;

import com.safetyintel.dto.PermitRequestDto;
import com.safetyintel.dto.VerdictResultDto;
import com.safetyintel.entity.MaintenanceLog;
import com.safetyintel.entity.Permit;
import com.safetyintel.entity.SensorReading;
import com.safetyintel.repository.MaintenanceLogRepository;
import com.safetyintel.repository.PermitRepository;
import com.safetyintel.repository.SensorReadingRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Digital Permit Intelligence Agent.
 *
 * This is a direct port of the validated Python prototype
 * (risk-engine/engine/permit_intelligence_agent.py) so the same scoring
 * logic that was proven against the synthetic ground-truth dataset
 * (5/5 seeded scenarios correctly escalated under continuous monitoring,
 * 0 false positives) is available live, via REST, against real-time data.
 *
 * Two evaluation modes:
 *   - Pre-issuance gate check: evaluate a NEW permit request using only
 *     data available up to the requested start time.
 *   - Continuous monitoring: re-evaluate an ALREADY-ACTIVE permit using
 *     data available up to "now", catching conditions that developed
 *     after issuance.
 */
@Service
public class PermitIntelligenceService {

    private static final BigDecimal GAS_ALARM_THRESHOLD = new BigDecimal("85.0");
    private static final BigDecimal GAS_ELEVATED_THRESHOLD = new BigDecimal("60.0");
    private static final int MAINTENANCE_LOOKBACK_HOURS = 6;
    private static final int RECENT_GAS_LOOKBACK_HOURS = 2;
    private static final Set<String> HAZARDOUS_PERMIT_TYPES = Set.of("hot_work", "confined_space_entry");

    private static final int BLOCK_THRESHOLD = 75;
    private static final int FLAG_THRESHOLD = 40;

    private final SensorReadingRepository sensorReadingRepository;
    private final PermitRepository permitRepository;
    private final MaintenanceLogRepository maintenanceLogRepository;

    public PermitIntelligenceService(
            SensorReadingRepository sensorReadingRepository,
            PermitRepository permitRepository,
            MaintenanceLogRepository maintenanceLogRepository
    ) {
        this.sensorReadingRepository = sensorReadingRepository;
        this.permitRepository = permitRepository;
        this.maintenanceLogRepository = maintenanceLogRepository;
    }

    /** Pre-issuance gate check, or continuous-monitoring re-check - same core logic either way. */
    public VerdictResultDto evaluate(PermitRequestDto request, String excludePermitId) {
        double riskScore = 0;
        List<String> reasons = new ArrayList<>();
        List<String> controls = new ArrayList<>();

        boolean isHazardousType = HAZARDOUS_PERMIT_TYPES.contains(request.getPermitType());

        // --- Signal 1: recent gas trend in the zone ---
        LocalDateTime gasLookbackStart = request.getRequestedStart().minusHours(RECENT_GAS_LOOKBACK_HOURS);
        List<SensorReading> recentReadings = sensorReadingRepository
                .findByZoneIdAndReadingTimestampBetweenOrderByReadingTimestampAsc(
                        request.getZoneId(), gasLookbackStart, request.getRequestedStart());

        BigDecimal maxRecentGas = recentReadings.stream()
                .map(SensorReading::getGasPctLel)
                .max(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);

        if (isHazardousType && maxRecentGas.compareTo(GAS_ELEVATED_THRESHOLD) >= 0) {
            double proximityScore = (maxRecentGas.doubleValue() / GAS_ALARM_THRESHOLD.doubleValue()) * 60;
            riskScore += proximityScore;
            reasons.add(String.format(
                    "Gas readings in %s were at %.1f%% LEL in the %dh before this %s request - " +
                    "elevated, though below the %.0f%% SCADA alarm threshold.",
                    request.getZoneId(), maxRecentGas.doubleValue(), RECENT_GAS_LOOKBACK_HOURS,
                    request.getPermitType().replace("_", " "), GAS_ALARM_THRESHOLD.doubleValue()));
            controls.add("Continuous gas monitoring with a dedicated standby observer for the permit duration");
        }

        // --- Signal 2: recent maintenance activity in the zone ---
        LocalDateTime maintLookbackStart = request.getRequestedStart().minusHours(MAINTENANCE_LOOKBACK_HOURS);
        List<MaintenanceLog> recentMaintenance = maintenanceLogRepository.findRecentInZone(
                request.getZoneId(), maintLookbackStart, request.getRequestedStart());

        if (isHazardousType && !recentMaintenance.isEmpty()) {
            riskScore += 25;
            String activities = recentMaintenance.stream()
                    .map(MaintenanceLog::getActivity)
                    .reduce((a, b) -> a + ", " + b)
                    .orElse("");
            reasons.add(String.format(
                    "Maintenance activity (%s) occurred in %s within the last %dh - " +
                    "equipment may not have returned to fully stable state.",
                    activities, request.getZoneId(), MAINTENANCE_LOOKBACK_HOURS));
            controls.add("Post-maintenance verification check-off before permit activation");
        }

        // --- Signal 3: conflicting overlapping permits ---
        List<Permit> overlapping = permitRepository.findOverlapping(
                request.getZoneId(), request.getRequestedStart(), request.getRequestedEnd());

        for (Permit other : overlapping) {
            if (excludePermitId != null && excludePermitId.equals(other.getPermitId())) {
                continue;
            }
            boolean conflicts = isConflictingPair(request.getPermitType(), other.getPermitType().name());
            if (conflicts) {
                riskScore += 35;
                LocalDateTime overlapStart = request.getRequestedStart().isAfter(other.getIssuedAt())
                        ? request.getRequestedStart() : other.getIssuedAt();
                LocalDateTime overlapEnd = request.getRequestedEnd().isBefore(other.getValidUntil())
                        ? request.getRequestedEnd() : other.getValidUntil();
                reasons.add(String.format(
                        "Conflicts with active permit %s (%s) in the same zone, overlapping from %s to %s.",
                        other.getPermitId(), other.getPermitType().name().replace("_", " "),
                        overlapStart, overlapEnd));
                controls.add("Sequence with permit " + other.getPermitId() + " instead of running concurrently");
            }
        }

        int finalScore = Math.min(99, Math.round((float) riskScore));

        String verdict;
        if (finalScore >= BLOCK_THRESHOLD) {
            verdict = "BLOCK";
        } else if (finalScore >= FLAG_THRESHOLD) {
            verdict = "FLAG";
        } else {
            verdict = "APPROVE";
            reasons.add(String.format("No compound risk signal found for this %s request in %s.",
                    request.getPermitType().replace("_", " "), request.getZoneId()));
        }

        return new VerdictResultDto(
                verdict,
                finalScore,
                reasons,
                "APPROVE".equals(verdict) ? List.of() : controls
        );
    }

    private boolean isConflictingPair(String typeA, String typeB) {
        Set<String> pair = Set.of(typeA, typeB);
        return pair.equals(HAZARDOUS_PERMIT_TYPES);
    }
}
