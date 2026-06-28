package com.safetyintel.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class VerdictResultDto {
    private String verdict;       // APPROVE / FLAG / BLOCK
    private int riskScore;
    private List<String> reasons;
    private List<String> recommendedControls;

    public String explanation() {
        StringBuilder sb = new StringBuilder();
        sb.append("[").append(verdict).append("] Risk score: ").append(riskScore).append("/100. ");
        if (reasons != null && !reasons.isEmpty()) {
            sb.append(String.join(" ", reasons));
        }
        if (recommendedControls != null && !recommendedControls.isEmpty()) {
            sb.append(" Recommended controls: ").append(String.join("; ", recommendedControls)).append(".");
        }
        return sb.toString();
    }
}
