package com.safetyintel.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "permit_verdicts")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PermitVerdict {

    public enum EvaluationMode {
        pre_issuance_gate_check, continuous_monitoring
    }

    public enum Verdict {
        APPROVE, FLAG, BLOCK
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "verdict_id")
    private Long verdictId;

    @Column(name = "permit_id", length = 40)
    private String permitId;

    @Enumerated(EnumType.STRING)
    @Column(name = "evaluation_mode", nullable = false)
    private EvaluationMode evaluationMode;

    @Column(name = "zone_id", nullable = false, length = 10)
    private String zoneId;

    @Column(name = "permit_type", nullable = false, length = 50)
    private String permitType;

    @Column(name = "evaluated_at", nullable = false)
    private LocalDateTime evaluatedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Verdict verdict;

    @Column(name = "risk_score", nullable = false)
    private Integer riskScore;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "recommended_controls", columnDefinition = "TEXT")
    private String recommendedControls;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;
}
