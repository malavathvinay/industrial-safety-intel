package com.safetyintel.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "zones")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Zone {

    @Id
    @Column(name = "zone_id", length = 10)
    private String zoneId;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(name = "hazard_class", nullable = false, length = 50)
    private String hazardClass;

    @Column(name = "grid_x", nullable = false)
    private Integer gridX;

    @Column(name = "grid_y", nullable = false)
    private Integer gridY;
}
