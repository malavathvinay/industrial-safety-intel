package com.safetyintel.service;

import com.opencsv.CSVReader;
import com.safetyintel.entity.*;
import com.safetyintel.repository.*;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.FileReader;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Imports the CSV files produced by the Python risk-engine
 * (data generator + compound risk engine + permit agent) into MySQL on
 * application startup, so the live backend and dashboard serve the exact
 * same validated dataset that was used to compute the headline metrics
 * (5/5 recall, 0 false positives, ~3h average lead time).
 *
 * This is a one-time seed - in a real deployment, sensor_readings would
 * stream in continuously instead. For the hackathon prototype, this gives
 * us a complete, realistic 30-day history to demo against immediately.
 */
@Service
public class DataSeedService {

    @Value("${app.seed.data-dir}")
    private String dataDir;

    @Value("${app.seed.enabled}")
    private boolean seedEnabled;

    private final ZoneRepository zoneRepository;
    private final SensorReadingRepository sensorReadingRepository;
    private final PermitRepository permitRepository;
    private final MaintenanceLogRepository maintenanceLogRepository;
    private final RiskEventRepository riskEventRepository;
    private final DetectionScoringRepository detectionScoringRepository;

    private static final DateTimeFormatter TS_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public DataSeedService(
            ZoneRepository zoneRepository,
            SensorReadingRepository sensorReadingRepository,
            PermitRepository permitRepository,
            MaintenanceLogRepository maintenanceLogRepository,
            RiskEventRepository riskEventRepository,
            DetectionScoringRepository detectionScoringRepository
    ) {
        this.zoneRepository = zoneRepository;
        this.sensorReadingRepository = sensorReadingRepository;
        this.permitRepository = permitRepository;
        this.maintenanceLogRepository = maintenanceLogRepository;
        this.riskEventRepository = riskEventRepository;
        this.detectionScoringRepository = detectionScoringRepository;
    }

    @PostConstruct
    public void seedIfEmpty() {
        if (!seedEnabled) return;
        if (!zoneRepository.findAll().isEmpty()) {
            return; // already seeded
        }

        try {
            seedZones();
            seedSensorReadings();
            seedPermits();
            seedMaintenanceLogs();
            seedRiskEvents();
            seedDetectionScoring();
            System.out.println("[DataSeedService] Seed complete.");
        } catch (Exception e) {
            System.err.println("[DataSeedService] Seed failed - dashboard will run on empty data " +
                    "until you fix the CSV path (app.seed.data-dir) or re-run the Python generator: " + e.getMessage());
        }
    }

    private void seedZones() {
        // Mirrors risk-engine/data/plant_config.py - kept in sync manually since
        // this is a fixed, small reference list.
        List<Zone> zones = List.of(
                new Zone("Z1", "Coke Oven Battery", "confined_space_gas", 1, 1),
                new Zone("Z2", "Blast Furnace Area", "high_temp_gas", 2, 1),
                new Zone("Z3", "Rolling Mill", "mechanical", 3, 1),
                new Zone("Z4", "Raw Material Yard", "dust_particulate", 1, 2),
                new Zone("Z5", "Maintenance Bay", "hot_work", 2, 2),
                new Zone("Z6", "Control Room", "low_risk", 3, 2)
        );
        zoneRepository.saveAll(zones);
    }

    private void seedSensorReadings() throws Exception {
        try (CSVReader reader = new CSVReader(new FileReader(dataDir + "/sensor_readings.csv"))) {
            String[] header = reader.readNext(); // skip header
            String[] row;
            List<SensorReading> batch = new java.util.ArrayList<>();
            while ((row = reader.readNext()) != null) {
                // columns: reading_id, zone_id, timestamp, gas_pct_lel, temperature_c, gas_alarm_fired, temp_alarm_fired
                SensorReading reading = new SensorReading(
                        row[0], row[1], LocalDateTime.parse(row[2], TS_FORMAT),
                        new BigDecimal(row[3]), new BigDecimal(row[4]),
                        Boolean.parseBoolean(row[5]), Boolean.parseBoolean(row[6])
                );
                batch.add(reading);
                if (batch.size() >= 1000) {
                    sensorReadingRepository.saveAll(batch);
                    batch.clear();
                }
            }
            if (!batch.isEmpty()) {
                sensorReadingRepository.saveAll(batch);
            }
        }
    }

    private void seedPermits() throws Exception {
        try (CSVReader reader = new CSVReader(new FileReader(dataDir + "/permits.csv"))) {
            reader.readNext(); // header
            String[] row;
            List<Permit> batch = new java.util.ArrayList<>();
            while ((row = reader.readNext()) != null) {
                // columns: permit_id, zone_id, permit_type, issued_at, valid_until, issued_by,
                //          status, is_seeded_scenario, scenario_id
                Permit permit = new Permit();
                permit.setPermitId(row[0]);
                permit.setZoneId(row[1]);
                permit.setPermitType(Permit.PermitType.valueOf(row[2]));
                permit.setIssuedAt(LocalDateTime.parse(row[3], TS_FORMAT));
                permit.setValidUntil(LocalDateTime.parse(row[4], TS_FORMAT));
                permit.setIssuedBy(row[5]);
                permit.setStatus(Permit.PermitStatus.valueOf(row[6]));
                permit.setIsSeededScenario(Boolean.parseBoolean(row[7]));
                permit.setScenarioId(row.length > 8 && !row[8].isEmpty() && !row[8].equals("None") ? row[8] : null);
                batch.add(permit);
            }
            permitRepository.saveAll(batch);
        }
    }

    private void seedMaintenanceLogs() throws Exception {
        try (CSVReader reader = new CSVReader(new FileReader(dataDir + "/maintenance_logs.csv"))) {
            reader.readNext(); // header
            String[] row;
            List<MaintenanceLog> batch = new java.util.ArrayList<>();
            while ((row = reader.readNext()) != null) {
                // columns: maintenance_id, zone_id, activity, started_at, completed_at,
                //          technician, is_seeded_scenario, scenario_id
                MaintenanceLog log = new MaintenanceLog();
                log.setMaintenanceId(row[0]);
                log.setZoneId(row[1]);
                log.setActivity(row[2]);
                log.setStartedAt(LocalDateTime.parse(row[3], TS_FORMAT));
                log.setCompletedAt(LocalDateTime.parse(row[4], TS_FORMAT));
                log.setTechnician(row[5]);
                log.setIsSeededScenario(Boolean.parseBoolean(row[6]));
                log.setScenarioId(row.length > 7 && !row[7].isEmpty() && !row[7].equals("None") ? row[7] : null);
                batch.add(log);
            }
            maintenanceLogRepository.saveAll(batch);
        }
    }

    private void seedRiskEvents() throws Exception {
        try (CSVReader reader = new CSVReader(new FileReader(dataDir + "/risk_events.csv"))) {
            reader.readNext(); // header
            String[] row;
            List<RiskEvent> batch = new java.util.ArrayList<>();
            while ((row = reader.readNext()) != null) {
                // columns: risk_event_id, rule, zone_id, permit_id, scenario_id, detected_at,
                //          incident_window_start, incident_window_end, max_gas_pct,
                //          maintenance_correlated, risk_score, explanation
                RiskEvent event = new RiskEvent();
                event.setRiskEventId(row[0]);
                event.setRuleCode(row[1]);
                event.setZoneId(row[2]);
                event.setPermitId(row[3].isEmpty() ? null : row[3]);
                event.setScenarioId(row[4].isEmpty() || row[4].equals("None") ? null : row[4]);
                event.setDetectedAt(LocalDateTime.parse(row[5], TS_FORMAT));
                event.setIncidentWindowStart(row[6].isEmpty() ? null : LocalDateTime.parse(row[6], TS_FORMAT));
                event.setIncidentWindowEnd(row[7].isEmpty() ? null : LocalDateTime.parse(row[7], TS_FORMAT));
                event.setMaxGasPct(row[8].isEmpty() || row[8].equals("None") ? null : new BigDecimal(row[8]));
                event.setMaintenanceCorrelated(Boolean.parseBoolean(row[9]));
                event.setRiskScore(Integer.parseInt(row[10]));
                event.setExplanation(row[11]);
                batch.add(event);
            }
            riskEventRepository.saveAll(batch);
        }
    }

    private void seedDetectionScoring() throws Exception {
        try (CSVReader reader = new CSVReader(new FileReader(dataDir + "/detection_scoring.csv"))) {
            reader.readNext(); // header
            String[] row;
            List<DetectionScoring> batch = new java.util.ArrayList<>();
            while ((row = reader.readNext()) != null) {
                // columns: scenario_id, zone_id, description, detected_by_compound_engine,
                //          detected_by_single_sensor_baseline, first_detection_at, lead_time_minutes_vs_window_end
                DetectionScoring scoring = new DetectionScoring();
                scoring.setScenarioId(row[0]);
                scoring.setZoneId(row[1]);
                scoring.setDescription(row[2]);
                scoring.setDetectedByCompoundEngine(Boolean.parseBoolean(row[3]));
                scoring.setDetectedBySingleSensorBaseline(Boolean.parseBoolean(row[4]));
                scoring.setFirstDetectionAt(row[5].isEmpty() ? null : LocalDateTime.parse(row[5], TS_FORMAT));
                scoring.setLeadTimeMinutes(row[6].isEmpty() || row[6].equals("None") ? null : new BigDecimal(row[6]));
                batch.add(scoring);
            }
            detectionScoringRepository.saveAll(batch);
        }
    }
}
