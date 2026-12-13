package com.fredy.risks_service.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Datos que credits-service envía al aprobar o desembolsar. El actor y su rol los toma credits del
 * JWT; risks solo los registra. Grupo y score de buró salen de la última evaluación de análisis.
 */
public record StageEvaluationRequest(
        @NotNull @Positive Long creditRequestId,
        @NotBlank @Pattern(regexp = "APPROVAL|DISBURSEMENT") String stage,
        @NotBlank @Size(max = 100) String requestedBy,
        @NotBlank @Size(max = 40) String requestedRole,
        @NotNull @DecimalMin("0.01") BigDecimal requestedAmount,
        @NotNull @Min(1) @Max(120) Integer termMonths,
        @NotBlank @Pattern(regexp = "PERSONA_NATURAL|PERSONA_JURIDICA") String clientType,
        LocalDate birthDate,
        @DecimalMin("0.00") BigDecimal monthlyIncome,
        @DecimalMin("0.00") BigDecimal otherMonthlyObligations,
        BigDecimal paymentToIncomeRatio,
        BigDecimal debtToIncomeRatio,
        @Min(0) Integer incomeProofDocuments) {
}
