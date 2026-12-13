package com.fredy.policies_service.dto;

import com.fredy.policies_service.entity.AmortizationMethod;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record PolicyRequest(
        @NotBlank @Size(max = 255) String policyName,
        @NotNull @Min(0) @Max(100) Integer minScore,
        @NotNull @DecimalMin("0.00") BigDecimal maxAmountAutoApprove,
        @Min(0) @Max(100) Integer lowRiskMinScore,
        @Min(0) @Max(100) Integer mediumRiskMinScore,
        List<@jakarta.validation.Valid ApprovalRuleRequest> approvalRules,
        AmortizationMethod defaultAmortizationMethod,
        @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal lowRiskAnnualRate,
        @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal mediumRiskAnnualRate,
        @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal highRiskAnnualRate,
        @DecimalMin("0.01") BigDecimal minimumMonthlyIncome,
        @DecimalMin("0.01") @DecimalMax("100.00") BigDecimal maxPaymentToIncomeRatio,
        @DecimalMin("0.01") @DecimalMax("100.00") BigDecimal maxDebtToIncomeRatio,
        Boolean requireCodebtorBelowMinimumIncome,
        @NotBlank @Size(max = 1000) String changeReason,
        // null = conservar las reglas de la versión vigente; lista vacía = quitar todas.
        @Size(max = 50) List<@jakarta.validation.Valid PolicyRuleRequest> rules) {
}
