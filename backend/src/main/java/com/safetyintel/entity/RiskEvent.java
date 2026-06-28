package com.safetyintel.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "risk_events")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RiskEvent {

    @Id
    @Column(name = "risk_event_id", length = 40)
    private String riskEventId;

    @Column(name = "rule_code", nullable = false, length = 60)
    private String ruleCode;

    @Column(name = "zone_id", nullable = false, length = 10)
    private String zoneId;

    @Column(name = "permit_id", length = 80)
    private String permitId;

    @Column(name = "scenario_id", length = 20)
    private String scenarioId;

    @Column(name = "detected_at", nullable = false)
    private LocalDateTime detectedAt;

    @Column(name = "incident_window_start")
    private LocalDateTime incidentWindowStart;

    @Column(name = "incident_window_end")
    private LocalDateTime incidentWindowEnd;

    @Column(name = "max_gas_pct", precision = 5, scale = 2)
    private BigDecimal maxGasPct;

    @Column(name = "maintenance_correlated")
    private Boolean maintenanceCorrelated = false;

    @Column(name = "risk_score", nullable = false)
    private Integer riskScore;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String explanation;

    @Column(nullable = false)
    private Boolean acknowledged = false;

    @Column(name = "acknowledged_by")
    private Long acknowledgedBy;

    @Column(name = "acknowledged_at")
    private LocalDateTime acknowledgedAt;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;
}
