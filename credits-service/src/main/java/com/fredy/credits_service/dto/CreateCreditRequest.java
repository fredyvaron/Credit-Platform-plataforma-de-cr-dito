package com.fredy.credits_service.dto;

import com.fredy.credits_service.entity.AmortizationMethod;
import io.swagger.v3.oas.annotations.media.Schema;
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
        @Schema(example = "1") @NotNull @Positive Long clientId,
        @Schema(example = "5000000.00") @NotNull @DecimalMin("0.01") BigDecimal requestedAmount,
        @Schema(example = "12") @NotNull @Min(1) @Max(120) Integer termMonths,
        @Schema(example = "FRENCH") AmortizationMethod amortizationMethod,
        @Schema(example = "4500000.00") @NotNull @DecimalMin("0.01") BigDecimal monthlyIncome,
        @Schema(example = "500000.00") @NotNull @DecimalMin("0.00") BigDecimal otherMonthlyObligations,
        @Schema(example = "CERT-LABORAL-001.pdf") @NotBlank @Size(max = 255) String incomeProofReference,
        @Schema(example = "false") boolean pep,
        @Schema(example = "false") boolean foreignTaxResident,
        @Valid CoDebtorRequest coDebtor) {
}
