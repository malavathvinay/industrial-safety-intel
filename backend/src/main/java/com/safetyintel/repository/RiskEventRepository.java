package com.safetyintel.repository;

import com.safetyintel.entity.RiskEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RiskEventRepository extends JpaRepository<RiskEvent, String> {

    List<RiskEvent> findByZoneIdOrderByDetectedAtDesc(String zoneId);

    List<RiskEvent> findByAcknowledgedFalseOrderByRiskScoreDesc();

    List<RiskEvent> findAllByOrderByDetectedAtDesc();

    List<RiskEvent> findByRiskScoreGreaterThanEqualOrderByRiskScoreDesc(Integer minScore);
}
