package com.safetyintel.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "sensor_readings", indexes = {
        @Index(name = "idx_zone_time", columnList = "zone_id,reading_timestamp")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SensorReading {

    @Id
    @Column(name = "reading_id", length = 40)
    private String readingId;

    @Column(name = "zone_id", nullable = false, length = 10)
    private String zoneId;

    @Column(name = "reading_timestamp", nullable = false)
    private LocalDateTime readingTimestamp;

    @Column(name = "gas_pct_lel", nullable = false, precision = 5, scale = 2)
    private BigDecimal gasPctLel;

    @Column(name = "temperature_c", nullable = false, precision = 5, scale = 2)
    private BigDecimal temperatureC;

    @Column(name = "gas_alarm_fired", nullable = false)
    private Boolean gasAlarmFired = false;

    @Column(name = "temp_alarm_fired", nullable = false)
    private Boolean tempAlarmFired = false;
}
