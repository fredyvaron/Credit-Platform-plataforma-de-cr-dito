package com.fredy.credits_service.dto;

import com.fredy.credits_service.entity.AmortizationMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateCreditRequest(
        @NotNull @Positive Long clientId,
        @NotNull @DecimalMin("0.01") BigDecimal requestedAmount,
        @NotNull @Min(1) @Max(120) Integer termMonths,
        AmortizationMethod amortizationMethod,
        @NotNull @DecimalMin("0.01") BigDecimal monthlyIncome,
        @NotNull @DecimalMin("0.00") BigDecimal otherMonthlyObligations,
        @NotBlank @Size(max = 255) String incomeProofReference,
        boolean pep,
        boolean foreignTaxResident,
        @Valid CoDebtorRequest coDebtor) {
}
