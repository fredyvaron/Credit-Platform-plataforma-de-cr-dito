package com.fredy.policies_service.dto;

import com.fredy.policies_service.entity.PolicyRule;
import com.fredy.policies_service.entity.PolicyRuleCondition;

import java.math.BigDecimal;
import java.util.List;

public record PolicyRuleResponse(
        String code,
        String name,
        String message,
        String action,
        List<Condition> conditions,
        String stage,
        String requiredRole) {

    public record Condition(
            String variableCode,
            String operator,
            String literalValue,
            String referenceCode,
            BigDecimal multiplier,
            Integer groupIndex,
            String compareVariableCode) {

        static Condition from(PolicyRuleCondition condition) {
            return new Condition(
                    condition.getVariableCode(),
                    condition.getOperator(),
                    condition.getLiteralValue(),
                    condition.getReferenceCode(),
                    condition.getMultiplier(),
                    condition.getGroupIndex(),
                    condition.getCompareVariableCode());
        }
    }

    public static PolicyRuleResponse from(PolicyRule rule) {
        return new PolicyRuleResponse(
                rule.getCode(),
                rule.getName(),
                rule.getMessage(),
                rule.getAction(),
                rule.getConditions().stream().map(Condition::from).toList(),
                rule.getStage(),
                rule.getRequiredRole());
    }
}
