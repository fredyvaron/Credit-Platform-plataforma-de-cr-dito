package com.fredy.credits_service.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Corrección del asesor tras una devolución por reglas de riesgo. Los campos nulos no cambian. */
public record CorrectCreditRequest(
        @DecimalMin("0.01") BigDecimal requestedAmount,
        @Min(1) @Max(120) Integer termMonths,
        @DecimalMin("0.01") BigDecimal monthlyIncome,
        @DecimalMin("0.00") BigDecimal otherMonthlyObligations,
        @Size(max = 255) String incomeProofReference,
        @NotBlank @Size(max = 1000) String reason) {
}
