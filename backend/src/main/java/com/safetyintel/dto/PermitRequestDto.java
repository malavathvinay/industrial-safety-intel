package com.safetyintel.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class PermitRequestDto {

    @NotBlank
    private String zoneId;

    @NotBlank
    private String permitType; // hot_work, confined_space_entry, electrical_isolation, general_maintenance

    @NotNull
    private LocalDateTime requestedStart;

    @NotNull
    private LocalDateTime requestedEnd;

    private String requestedBy;
}
