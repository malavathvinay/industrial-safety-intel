package com.safetyintel.controller;

import com.safetyintel.dto.PermitRequestDto;
import com.safetyintel.dto.VerdictResultDto;
import com.safetyintel.entity.Permit;
import com.safetyintel.entity.PermitVerdict;
import com.safetyintel.repository.PermitRepository;
import com.safetyintel.repository.PermitVerdictRepository;
import com.safetyintel.service.PermitIntelligenceService;
import com.safetyintel.websocket.AlertBroadcaster;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/permits")
public class PermitController {

    private final PermitRepository permitRepository;
    private final PermitVerdictRepository permitVerdictRepository;
    private final PermitIntelligenceService permitIntelligenceService;
    private final AlertBroadcaster alertBroadcaster;

    public PermitController(
            PermitRepository permitRepository,
            PermitVerdictRepository permitVerdictRepository,
            PermitIntelligenceService permitIntelligenceService,
            AlertBroadcaster alertBroadcaster
    ) {
        this.permitRepository = permitRepository;
        this.permitVerdictRepository = permitVerdictRepository;
        this.permitIntelligenceService = permitIntelligenceService;
        this.alertBroadcaster = alertBroadcaster;
    }

    @GetMapping
    public List<Permit> getAll() {
        return permitRepository.findAll();
    }

    @GetMapping("/zone/{zoneId}")
    public List<Permit> getByZone(@PathVariable String zoneId) {
        return permitRepository.findByZoneIdOrderByIssuedAtDesc(zoneId);
    }

    @GetMapping("/active")
    public List<Permit> getCurrentlyActive() {
        return permitRepository.findCurrentlyActive(LocalDateTime.now());
    }

    /**
     * THE CORE DEMO ENDPOINT: submit a new permit request and get a live
     * verdict from the Digital Permit Intelligence Agent (pre-issuance
     * gate check mode). Persists both the permit (status set from verdict)
     * and the verdict record, and broadcasts it over WebSocket so the
     * dashboard updates in real time.
     */
    @PostMapping("/evaluate")
    public VerdictResultDto evaluateNewPermit(@Valid @RequestBody PermitRequestDto request) {
        VerdictResultDto result = permitIntelligenceService.evaluate(request, null);

        // Persist the permit itself
        Permit permit = new Permit();
        permit.setPermitId("PTW-LIVE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        permit.setZoneId(request.getZoneId());
        permit.setPermitType(Permit.PermitType.valueOf(request.getPermitType()));
        permit.setIssuedAt(request.getRequestedStart());
        permit.setValidUntil(request.getRequestedEnd());
        permit.setIssuedBy(request.getRequestedBy());
        permit.setStatus(mapVerdictToStatus(result.getVerdict()));
        permit.setIsSeededScenario(false);
        permitRepository.save(permit);

        // Persist the verdict
        PermitVerdict verdict = new PermitVerdict();
        verdict.setPermitId(permit.getPermitId());
        verdict.setEvaluationMode(PermitVerdict.EvaluationMode.pre_issuance_gate_check);
        verdict.setZoneId(request.getZoneId());
        verdict.setPermitType(request.getPermitType());
        verdict.setEvaluatedAt(LocalDateTime.now());
        verdict.setVerdict(PermitVerdict.Verdict.valueOf(result.getVerdict()));
        verdict.setRiskScore(result.getRiskScore());
        verdict.setExplanation(result.explanation());
        verdict.setRecommendedControls(String.join("; ", result.getRecommendedControls()));
        permitVerdictRepository.save(verdict);

        alertBroadcaster.broadcastPermitVerdict(verdict);

        return result;
    }

    /**
     * Continuous monitoring: re-evaluate an already-active permit using only
     * data available up to "now" (or a supplied `asOf` timestamp for demo
     * replay). This is what catches conditions that developed AFTER issuance.
     */
    @PostMapping("/{permitId}/monitor")
    public VerdictResultDto monitorActivePermit(
            @PathVariable String permitId,
            @RequestParam(required = false) LocalDateTime asOf
    ) {
        Permit permit = permitRepository.findById(permitId)
                .orElseThrow(() -> new RuntimeException("Permit not found: " + permitId));

        LocalDateTime evalTime = asOf != null ? asOf : LocalDateTime.now();

        PermitRequestDto pseudoRequest = new PermitRequestDto();
        pseudoRequest.setZoneId(permit.getZoneId());
        pseudoRequest.setPermitType(permit.getPermitType().name());
        pseudoRequest.setRequestedStart(evalTime);
        pseudoRequest.setRequestedEnd(permit.getValidUntil());
        pseudoRequest.setRequestedBy(permit.getIssuedBy());

        VerdictResultDto result = permitIntelligenceService.evaluate(pseudoRequest, permitId);

        PermitVerdict verdict = new PermitVerdict();
        verdict.setPermitId(permitId);
        verdict.setEvaluationMode(PermitVerdict.EvaluationMode.continuous_monitoring);
        verdict.setZoneId(permit.getZoneId());
        verdict.setPermitType(permit.getPermitType().name());
        verdict.setEvaluatedAt(evalTime);
        verdict.setVerdict(PermitVerdict.Verdict.valueOf(result.getVerdict()));
        verdict.setRiskScore(result.getRiskScore());
        verdict.setExplanation(result.explanation());
        verdict.setRecommendedControls(String.join("; ", result.getRecommendedControls()));
        permitVerdictRepository.save(verdict);

        if (!"APPROVE".equals(result.getVerdict())) {
            permit.setStatus(mapVerdictToStatus(result.getVerdict()));
            permitRepository.save(permit);
        }

        alertBroadcaster.broadcastPermitVerdict(verdict);

        return result;
    }

    @GetMapping("/{permitId}/verdict-history")
    public List<PermitVerdict> getVerdictHistory(@PathVariable String permitId) {
        return permitVerdictRepository.findByPermitIdOrderByEvaluatedAtDesc(permitId);
    }

    private Permit.PermitStatus mapVerdictToStatus(String verdict) {
        return switch (verdict) {
            case "BLOCK" -> Permit.PermitStatus.blocked;
            case "FLAG" -> Permit.PermitStatus.flagged;
            default -> Permit.PermitStatus.approved;
        };
    }
}
