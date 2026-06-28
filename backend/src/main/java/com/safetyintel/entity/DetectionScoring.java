package com.safetyintel.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "detection_scoring")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DetectionScoring {

    @Id
    @Column(name = "scenario_id", length = 20)
    private String scenarioId;

    @Column(name = "zone_id", nullable = false, length = 10)
    private String zoneId;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "detected_by_compound_engine")
    private Boolean detectedByCompoundEngine;

    @Column(name = "detected_by_single_sensor_baseline")
    private Boolean detectedBySingleSensorBaseline;

    @Column(name = "first_detection_at")
    private LocalDateTime firstDetectionAt;

    @Column(name = "lead_time_minutes", precision = 8, scale = 2)
    private BigDecimal leadTimeMinutes;
}
