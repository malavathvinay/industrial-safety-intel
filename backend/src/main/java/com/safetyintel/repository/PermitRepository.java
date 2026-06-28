package com.safetyintel.repository;

import com.safetyintel.entity.Permit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface PermitRepository extends JpaRepository<Permit, String> {

    List<Permit> findByZoneIdOrderByIssuedAtDesc(String zoneId);

    List<Permit> findByStatusOrderByIssuedAtDesc(Permit.PermitStatus status);

    @Query("SELECT p FROM Permit p WHERE p.zoneId = :zoneId " +
           "AND p.issuedAt < :end AND p.validUntil > :start")
    List<Permit> findOverlapping(
            @Param("zoneId") String zoneId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);

    @Query("SELECT p FROM Permit p WHERE p.validUntil >= :now AND p.issuedAt <= :now")
    List<Permit> findCurrentlyActive(@Param("now") LocalDateTime now);
}
