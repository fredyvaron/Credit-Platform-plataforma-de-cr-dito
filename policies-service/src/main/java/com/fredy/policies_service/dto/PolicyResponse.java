package com.fredy.policies_service.dto;

import com.fredy.policies_service.entity.AmortizationMethod;
import com.fredy.policies_service.entity.RiskPolicy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record PolicyResponse(
        Long id,
        String policyName,
        Integer minScore,
        BigDecimal maxAmountAutoApprove,
        Integer lowRiskMinScore,
        Integer mediumRiskMinScore,
        AmortizationMethod defaultAmortizationMethod,
        BigDecimal lowRiskAnnualRate,
        BigDecimal mediumRiskAnnualRate,
        BigDecimal highRiskAnnualRate,
        BigDecimal minimumMonthlyIncome,
        BigDecimal maxPaymentToIncomeRatio,
        BigDecimal maxDebtToIncomeRatio,
        boolean requireCodebtorBelowMinimumIncome,
        Integer revision,
        String createdBy,
        String updatedBy,
        Instant updatedAt,
        String changeReason,
        List<ApprovalRuleResponse> approvalRules,
        List<PolicyRuleResponse> rules) {

    public static PolicyResponse from(RiskPolicy policy) {
        return new PolicyResponse(
                policy.getId(),
                policy.getPolicyName(),
                policy.getMinScore(),
                policy.getMaxAmountAutoApprove(),
                policy.getLowRiskMinScore(),
                policy.getMediumRiskMinScore(),
                policy.getDefaultAmortizationMethod(),
                policy.getLowRiskAnnualRate(),
                policy.getMediumRiskAnnualRate(),
                policy.getHighRiskAnnualRate(),
                policy.getMinimumMonthlyIncome(),
                policy.getMaxPaymentToIncomeRatio(),
                policy.getMaxDebtToIncomeRatio(),
                policy.isRequireCodebtorBelowMinimumIncome(),
                policy.getRevision(),
                policy.getCreatedBy(),
                policy.getUpdatedBy(),
                policy.getUpdatedAt(),
                policy.getChangeReason(),
                policy.getApprovalRules().stream().map(ApprovalRuleResponse::from).toList(),
                policy.getRules().stream().map(PolicyRuleResponse::from).toList());
    }
}
