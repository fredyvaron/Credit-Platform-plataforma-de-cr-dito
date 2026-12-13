package com.fredy.credits_service.client;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Detalle de la última evaluación automática, tal como lo entrega risks-service. */
public record RiskEvaluationDetail(
        Long id,
        Long creditRequestId,
        Integer score,
        String result,
        String riskLevel,
        Long policyId,
        Integer policyRevision,
        String riskGroup,
        Integer bureauScore,
        String bureauSource,
        Integer applicantAge,
        Instant evaluatedAt,
        List<Condition> failedConditions) {

    public record Condition(
            String ruleCode,
            String ruleName,
            String ruleMessage,
            String variableCode,
            String variableLabel,
            String operator,
            String threshold,
            String actualValue,
            String referenceCode,
            Integer referenceYear,
            BigDecimal multiplier,
            String action,
            String compareVariableCode) {
    }
}
