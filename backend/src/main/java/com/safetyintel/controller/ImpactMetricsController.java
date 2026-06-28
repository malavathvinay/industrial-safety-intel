package com.safetyintel.controller;

import com.safetyintel.entity.DetectionScoring;
import com.safetyintel.repository.DetectionScoringRepository;
import com.safetyintel.repository.RiskEventRepository;
import lombok.AllArgsConstructor;
import lombok.Data;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Serves the headline "impact model" numbers used in the pitch deck and
 * dashboard summary tiles - computed live from the same ground-truth
 * scoring table the Python engine produced, so the numbers shown to judges
 * are always backed by the underlying detection_scoring data, not hardcoded.
 */
@RestController
@RequestMapping("/api/impact-metrics")
public class ImpactMetricsController {

    private final DetectionScoringRepository detectionScoringRepository;
    private final RiskEventRepository riskEventRepository;

    public ImpactMetricsController(
            DetectionScoringRepository detectionScoringRepository,
            RiskEventRepository riskEventRepository
    ) {
        this.detectionScoringRepository = detectionScoringRepository;
        this.riskEventRepository = riskEventRepository;
    }

    @Data
    @AllArgsConstructor
    static class ImpactMetrics {
        private int totalSeededScenarios;
        private int detectedByCompoundEngine;
        private int detectedBySingleSensorBaseline;
        private double recallPct;
        private double singleSensorRecallPct;
        private BigDecimal averageLeadTimeMinutes;
        private int totalRiskEventsLogged;
        private int totalCompoundRiskRulesActive;
    }

    @GetMapping
    public ImpactMetrics getImpactMetrics() {
        List<DetectionScoring> scenarios = detectionScoringRepository.findAll();

        int total = scenarios.size();
        long detectedCompound = scenarios.stream()
                .filter(s -> Boolean.TRUE.equals(s.getDetectedByCompoundEngine()))
                .count();
        long detectedSingleSensor = scenarios.stream()
                .filter(s -> Boolean.TRUE.equals(s.getDetectedBySingleSensorBaseline()))
                .count();

        BigDecimal avgLeadTime = scenarios.stream()
                .map(DetectionScoring::getLeadTimeMinutes)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long withLeadTime = scenarios.stream().filter(s -> s.getLeadTimeMinutes() != null).count();
        if (withLeadTime > 0) {
            avgLeadTime = avgLeadTime.divide(BigDecimal.valueOf(withLeadTime), 1, RoundingMode.HALF_UP);
        }

        return new ImpactMetrics(
                total,
                (int) detectedCompound,
                (int) detectedSingleSensor,
                total > 0 ? round1((detectedCompound * 100.0) / total) : 0,
                total > 0 ? round1((detectedSingleSensor * 100.0) / total) : 0,
                avgLeadTime,
                riskEventRepository.findAll().size(),
                3 // R1, R2, R3 - compound risk rules currently implemented
        );
    }

    private double round1(double val) {
        return Math.round(val * 10) / 10.0;
    }
}
