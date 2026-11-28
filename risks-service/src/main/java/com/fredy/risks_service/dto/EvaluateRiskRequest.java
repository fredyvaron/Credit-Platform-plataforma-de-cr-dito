package com.fredy.risks_service.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record EvaluateRiskRequest(
        @NotNull @Positive Long creditRequestId,
        @Size(max = 50) String clientSegment,
        @NotNull @DecimalMin("0.01") BigDecimal requestedAmount,
        @NotNull @Min(1) @Max(120) Integer termMonths) {
}
