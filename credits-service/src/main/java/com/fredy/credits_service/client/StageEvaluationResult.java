package com.fredy.credits_service.client;

import java.time.Instant;
import java.util.List;

/**
 * Resultado de las reglas de aprobación o desembolso que calcula risks-service.
 * outcome: PASS, BLOCK o REQUIRE_ROLE (solo los roles de requiredRoles, o GERENTE_RIESGO con motivo).
 */
public record StageEvaluationResult(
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

    public static final String PASS = "PASS";
    public static final String BLOCK = "BLOCK";
    public static final String REQUIRE_ROLE = "REQUIRE_ROLE";

    public List<String> requiredRoles() {
        return requiredRoles == null ? List.of() : requiredRoles;
    }

    public List<Condition> firedConditions() {
        return firedConditions == null ? List.of() : firedConditions;
    }

    /** Mensajes distintos de las reglas disparadas, para explicar el bloqueo. */
    public String messages() {
        return firedConditions().stream()
                .map(Condition::ruleMessage)
                .distinct()
                .reduce((left, right) -> left + " | " + right)
                .orElse("Regla de la política de riesgo");
    }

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
    }
}
