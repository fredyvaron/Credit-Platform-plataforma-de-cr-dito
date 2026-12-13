package com.fredy.risks_service.dto;

import com.fredy.risks_service.entity.StageEvaluation;
import com.fredy.risks_service.entity.StageEvaluationResult;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

/** outcome: PASS, BLOCK (ninguna acción posible) o REQUIRE_ROLE (solo los roles de requiredRoles). */
public record StageEvaluationResponse(
        Long id,
        Long creditRequestId,
        String stage,
        String outcome,
        List<String> requiredRoles,
        Long policyId,
        Integer policyRevision,
        String riskGroup,
        Integer bureauScore,
        String requestedBy,
        String requestedRole,
        Instant evaluatedAt,
        List<Condition> firedConditions) {

    public record Condition(
            String ruleCode,
            String ruleName,
            String ruleMessage,
            String action,
            String requiredRole,
            String variableCode,
            String variableLabel,
            String operator,
            String threshold,
            String actualValue,
            String compareVariableCode) {

        static Condition from(StageEvaluationResult result) {
            return new Condition(result.getRuleCode(), result.getRuleName(), result.getRuleMessage(),
                    result.getRuleAction(), result.getRequiredRole(), result.getVariableCode(),
                    result.getVariableLabel(), result.getOperator(), result.getThreshold(),
                    result.getActualValue(), result.getCompareVariableCode());
        }
    }

    public static StageEvaluationResponse from(StageEvaluation evaluation, List<StageEvaluationResult> results) {
        List<String> roles = evaluation.getRequiredRoles() == null
                ? List.of()
                : Arrays.asList(evaluation.getRequiredRoles().split(","));
        return new StageEvaluationResponse(evaluation.getId(), evaluation.getCreditRequestId(),
                evaluation.getStage(), evaluation.getOutcome(), roles, evaluation.getPolicyId(),
                evaluation.getPolicyRevision(), evaluation.getRiskGroup(), evaluation.getBureauScore(),
                evaluation.getRequestedBy(), evaluation.getRequestedRole(), evaluation.getEvaluatedAt(),
                results.stream().map(Condition::from).toList());
    }
}
