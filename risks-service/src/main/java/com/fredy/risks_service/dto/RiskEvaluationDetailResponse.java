package com.fredy.risks_service.dto;

import com.fredy.risks_service.entity.RiskEvaluation;
import com.fredy.risks_service.entity.RiskEvaluationRuleResult;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Detalle de la última evaluación automática de un crédito, con la copia fija de reglas incumplidas. */
public record RiskEvaluationDetailResponse(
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

        static Condition from(RiskEvaluationRuleResult result) {
            return new Condition(
                    result.getRuleCode(),
                    result.getRuleName(),
                    result.getRuleMessage(),
                    result.getVariableCode(),
                    result.getVariableLabel(),
                    result.getOperator(),
                    result.getThreshold(),
                    result.getActualValue(),
                    result.getReferenceCode(),
                    result.getReferenceYear(),
                    result.getMultiplier(),
                    result.getRuleAction() == null ? "RETURN_FOR_CORRECTION" : result.getRuleAction(),
                    result.getCompareVariableCode());
        }
    }

    public static RiskEvaluationDetailResponse from(
            RiskEvaluation evaluation, List<RiskEvaluationRuleResult> results) {
        return new RiskEvaluationDetailResponse(
                evaluation.getId(),
                evaluation.getCreditRequestId(),
                evaluation.getScore(),
                evaluation.getResult(),
                evaluation.getRiskLevel(),
                evaluation.getPolicyId(),
                evaluation.getPolicyRevision(),
                evaluation.getRiskGroup(),
                evaluation.getBureauScore(),
                evaluation.getBureauSource(),
                evaluation.getApplicantAge(),
                evaluation.getEvaluatedAt(),
                results.stream().map(Condition::from).toList());
    }
}
