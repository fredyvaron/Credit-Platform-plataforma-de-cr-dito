package com.fredy.risks_service.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Solicitud interna de credits-service. Los datos del cliente los obtuvo credits-service
 * desde clients-service; nunca vienen del usuario final.
 */
public record EvaluateRiskRequest(
        @NotNull @Positive Long creditRequestId,
        @Size(max = 50) String clientSegment,
        @NotNull @DecimalMin("0.01") BigDecimal requestedAmount,
        @NotNull @Min(1) @Max(120) Integer termMonths,
        @NotNull @Min(1) @Max(100) Integer attempt,
        @NotNull @Positive Long clientId,
        @NotBlank @Size(max = 255) String documentNumber,
        @NotBlank @Pattern(regexp = "PERSONA_NATURAL|PERSONA_JURIDICA") String clientType,
        LocalDate birthDate,
        @NotNull @DecimalMin("0.01") BigDecimal monthlyIncome) {
}
