package com.fredy.policies_service.dto;

import com.fredy.policies_service.entity.AmortizationMethod;
import com.fredy.policies_service.entity.RiskLevel;

import java.math.BigDecimal;

public record ApprovalRuleDecision(
        Long policyId,
        Long ruleId,
        String requiredRole,
        boolean officeScoped,
        RiskLevel clientRiskLevel,
        RiskLevel officeRiskLevel,
        AmortizationMethod amortizationMethod,
        BigDecimal annualInterestRate,
        BigDecimal minimumMonthlyIncome,
        BigDecimal maxPaymentToIncomeRatio,
        BigDecimal maxDebtToIncomeRatio,
        boolean requireCodebtorBelowMinimumIncome) {
}
