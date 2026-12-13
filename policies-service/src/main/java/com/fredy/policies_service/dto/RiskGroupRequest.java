package com.fredy.policies_service.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RiskGroupRequest(
        @NotBlank @Pattern(regexp = "GR\\d{1,2}") String code,
        @NotBlank @Size(max = 100) String name,
        @NotNull @Min(0) @Max(999) Integer minScore,
        @NotNull @Min(0) @Max(999) Integer maxScore,
        @NotBlank @Pattern(regexp = "LOW|MEDIUM|HIGH") String riskLevel,
        @NotBlank @Pattern(regexp = "STANDARD_FLOW|MANUAL_REVIEW|REJECT") String decision) {
}
