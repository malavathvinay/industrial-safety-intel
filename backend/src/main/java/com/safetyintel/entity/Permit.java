package com.safetyintel.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "permits")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Permit {

    public enum PermitType {
        hot_work, confined_space_entry, electrical_isolation, general_maintenance
    }

    public enum PermitStatus {
        pending, approved, flagged, blocked, closed, revoked
    }

    @Id
    @Column(name = "permit_id", length = 40)
    private String permitId;

    @Column(name = "zone_id", nullable = false, length = 10)
    private String zoneId;

    @Enumerated(EnumType.STRING)
    @Column(name = "permit_type", nullable = false)
    private PermitType permitType;

    @Column(name = "issued_at", nullable = false)
    private LocalDateTime issuedAt;

    @Column(name = "valid_until", nullable = false)
    private LocalDateTime validUntil;

    @Column(name = "issued_by", length = 150)
    private String issuedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PermitStatus status = PermitStatus.pending;

    @Column(name = "is_seeded_scenario")
    private Boolean isSeededScenario = false;

    @Column(name = "scenario_id", length = 20)
    private String scenarioId;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;
}
