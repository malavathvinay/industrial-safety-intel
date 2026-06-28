package com.safetyintel.repository;

import com.safetyintel.entity.MaintenanceLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface MaintenanceLogRepository extends JpaRepository<MaintenanceLog, String> {

    @Query("SELECT m FROM MaintenanceLog m WHERE m.zoneId = :zoneId " +
           "AND m.startedAt >= :lookbackStart AND m.startedAt <= :asOf")
    List<MaintenanceLog> findRecentInZone(
            @Param("zoneId") String zoneId,
            @Param("lookbackStart") LocalDateTime lookbackStart,
            @Param("asOf") LocalDateTime asOf);
}
