package com.safetyintel.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "maintenance_logs")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MaintenanceLog {

    @Id
    @Column(name = "maintenance_id", length = 40)
    private String maintenanceId;

    @Column(name = "zone_id", nullable = false, length = 10)
    private String zoneId;

    @Column(nullable = false)
    private String activity;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "completed_at", nullable = false)
    private LocalDateTime completedAt;

    @Column(length = 150)
    private String technician;

    @Column(name = "is_seeded_scenario")
    private Boolean isSeededScenario = false;

    @Column(name = "scenario_id", length = 20)
    private String scenarioId;
}
