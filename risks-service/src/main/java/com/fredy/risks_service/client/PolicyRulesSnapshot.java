package com.fredy.risks_service.client;

import java.math.BigDecimal;
import java.util.List;

/** Copia de las reglas activas que entrega policies-service (GET /api/policies/active/rules). */
public record PolicyRulesSnapshot(
        Long policyId,
        Integer revision,
        List<RiskGroupBand> riskGroups,
        List<Rule> rules,
        List<DerivedVariable> derivedVariables) {

    public static final String ANALYSIS = "ANALYSIS";

    public PolicyRulesSnapshot(Long policyId, Integer revision, List<RiskGroupBand> riskGroups, List<Rule> rules) {
        this(policyId, revision, riskGroups, rules, List.of());
    }

    /** Reglas de una etapa. Una regla sin etapa (versiones anteriores) es de análisis. */
    public List<Rule> rulesFor(String stage) {
        return rules == null ? List.of() : rules.stream()
                .filter(rule -> stage.equals(rule.stage() == null ? ANALYSIS : rule.stage()))
                .toList();
    }

    public List<DerivedVariable> derived() {
        return derivedVariables == null ? List.of() : derivedVariables;
    }

    /** riskLevel: LOW/MEDIUM/HIGH. decision: STANDARD_FLOW, MANUAL_REVIEW o REJECT. */
    public record RiskGroupBand(
            String code, String name, Integer minScore, Integer maxScore, String riskLevel, String decision) {
    }

    /** Fórmula aritmética que risks calcula a partir de otras variables. */
    public record DerivedVariable(String code, String label, String expression) {
    }

    /**
     * action: RETURN_FOR_CORRECTION o MANUAL_REVIEW (análisis), BLOCK o REQUIRE_ROLE (aprobación),
     * BLOCK (desembolso). Las condiciones del mismo groupIndex se combinan con Y; los grupos, con O.
     */
    public record Rule(
            String code,
            String name,
            String message,
            String action,
            List<Condition> conditions,
            String stage,
            String requiredRole) {

        public Rule(String code, String name, String message, String action, List<Condition> conditions) {
            this(code, name, message, action, conditions, ANALYSIS, null);
        }
    }

    /**
     * Umbral: threshold (valor fijo o salario mínimo ya resuelto) o compareVariableCode, la otra
     * variable multiplicada por multiplier si viene.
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

        public Condition(
                String variableCode,
                String variableLabel,
                String dataType,
                String operator,
                String threshold,
                String referenceCode,
                Integer referenceYear,
                BigDecimal referenceValue,
                BigDecimal multiplier) {
            this(variableCode, variableLabel, dataType, operator, threshold, referenceCode, referenceYear,
                    referenceValue, multiplier, 0, null, null);
        }

        public int group() {
            return groupIndex == null ? 0 : groupIndex;
        }
    }
}
