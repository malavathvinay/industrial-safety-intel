package com.safetyintel.repository;

import com.safetyintel.entity.DetectionScoring;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DetectionScoringRepository extends JpaRepository<DetectionScoring, String> {
}
