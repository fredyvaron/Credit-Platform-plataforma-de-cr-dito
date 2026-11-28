package com.fredy.credits_service.client;

import com.fredy.credits_service.entity.AmortizationMethod;

import java.math.BigDecimal;

public record PolicyRuleSnapshot(
        Long policyId,
        Long ruleId,
        String requiredRole,
        boolean officeScoped,
        AmortizationMethod amortizationMethod,
        BigDecimal annualInterestRate,
        BigDecimal minimumMonthlyIncome,
        BigDecimal maxPaymentToIncomeRatio,
        BigDecimal maxDebtToIncomeRatio,
        boolean requireCodebtorBelowMinimumIncome) {
}
