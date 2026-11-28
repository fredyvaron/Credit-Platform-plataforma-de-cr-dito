package com.fredy.policies_service.dto;

import com.fredy.policies_service.entity.PolicyApprovalRule;
import com.fredy.policies_service.entity.RiskLevel;

import java.math.BigDecimal;

public record ApprovalRuleResponse(
        Long id,
        BigDecimal minAmount,
        BigDecimal maxAmount,
        String officeCode,
        RiskLevel officeRiskLevel,
        RiskLevel clientRiskLevel,
        String requiredRole,
        boolean officeScoped,
        int priority,
        boolean active) {

    public static ApprovalRuleResponse from(PolicyApprovalRule rule) {
        return new ApprovalRuleResponse(
                rule.getId(),
                rule.getMinAmount(),
                rule.getMaxAmount(),
                rule.getOfficeCode(),
                rule.getOfficeRiskLevel(),
                rule.getClientRiskLevel(),
                rule.getRequiredRole(),
                rule.isOfficeScoped(),
                rule.getPriority(),
                rule.isActive());
    }
}
