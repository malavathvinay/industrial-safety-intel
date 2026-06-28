package com.safetyintel.repository;

import com.safetyintel.entity.SensorReading;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface SensorReadingRepository extends JpaRepository<SensorReading, String> {

    List<SensorReading> findByZoneIdAndReadingTimestampBetweenOrderByReadingTimestampAsc(
            String zoneId, LocalDateTime start, LocalDateTime end);

    List<SensorReading> findTop50ByZoneIdOrderByReadingTimestampDesc(String zoneId);

    List<SensorReading> findByReadingTimestampBetweenOrderByReadingTimestampAsc(
            LocalDateTime start, LocalDateTime end);
}
