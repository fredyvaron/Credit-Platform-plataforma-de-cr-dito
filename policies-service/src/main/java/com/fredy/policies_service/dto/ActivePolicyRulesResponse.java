package com.fredy.policies_service.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Copia interna (para risks-service) de las reglas de la versión activa, con los umbrales ya resueltos.
 * risks-service debe guardar estos valores tal cual en el detalle de cada evaluación.
 */
public record ActivePolicyRulesResponse(
        Long policyId,
        Integer revision,
        List<RiskGroupBand> riskGroups,
        List<Rule> rules,
        List<DerivedVariable> derivedVariables) {

    /** Fórmula de una variable derivada que usan las reglas; risks-service la calcula. */
    public record DerivedVariable(String code, String label, String expression) {
    }

    /** Grupos de riesgo activos (puntaje de buró 0-999) para clasificar al cliente. */
    public record RiskGroupBand(
            String code, String name, Integer minScore, Integer maxScore, String riskLevel, String decision) {
    }

    public record Rule(
            String code,
            String name,
            String message,
            String action,
            List<Condition> conditions,
            String stage,
            String requiredRole) {
    }

    /**
     * threshold es el valor efectivo a comparar. Si viene de un valor de referencia, se informan
     * referenceCode, referenceYear, referenceValue y multiplier para dejar trazabilidad.
     */
    public record Condition(
            String variableCode,
            String variableLabel,
            String dataType,
            String operator,
            String threshold,
            String referenceCode,
            Integer referenceYear,
            BigDecimal referenceValue,
            BigDecimal multiplier,
            Integer groupIndex,
            String compareVariableCode,
            String compareVariableLabel) {
    }
}
