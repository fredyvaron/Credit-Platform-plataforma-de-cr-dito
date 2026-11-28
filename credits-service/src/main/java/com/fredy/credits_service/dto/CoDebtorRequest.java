package com.fredy.credits_service.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CoDebtorRequest(
        @NotBlank @Size(max = 150) String fullName,
        @NotBlank @Size(max = 50) String documentNumber,
        @NotNull @DecimalMin("0.01") BigDecimal monthlyIncome,
        @NotNull @DecimalMin("0.00") BigDecimal otherMonthlyObligations,
        @NotBlank @Size(max = 255) String incomeProofReference,
        boolean consent,
        boolean pep,
        boolean foreignTaxResident) {
}
