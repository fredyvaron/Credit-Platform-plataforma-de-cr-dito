package com.fredy.risks_service.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record RiskEvaluationRequest(
        @NotNull @Positive Long creditRequestId,
        @NotNull @Min(0) @Max(100) Integer score,
        @NotBlank @Pattern(regexp = "APPROVED|MANUAL_REVIEW|REJECTED") String result,
        @NotBlank @Size(max = 255) String analystName) {
}
