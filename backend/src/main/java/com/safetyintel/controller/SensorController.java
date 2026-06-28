package com.safetyintel.controller;

import com.safetyintel.entity.SensorReading;
import com.safetyintel.repository.SensorReadingRepository;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/sensors")
public class SensorController {

    private final SensorReadingRepository sensorReadingRepository;

    public SensorController(SensorReadingRepository sensorReadingRepository) {
        this.sensorReadingRepository = sensorReadingRepository;
    }

    /** Latest readings for a zone - used for the live dashboard tiles. */
    @GetMapping("/zone/{zoneId}/latest")
    public List<SensorReading> getLatestForZone(@PathVariable String zoneId) {
        return sensorReadingRepository.findTop50ByZoneIdOrderByReadingTimestampDesc(zoneId);
    }

    /** Time-range query - used for the zone trend chart. */
    @GetMapping("/zone/{zoneId}/range")
    public List<SensorReading> getRangeForZone(
            @PathVariable String zoneId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end
    ) {
        return sensorReadingRepository.findByZoneIdAndReadingTimestampBetweenOrderByReadingTimestampAsc(
                zoneId, start, end);
    }
}
