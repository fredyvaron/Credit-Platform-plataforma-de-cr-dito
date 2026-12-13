package com.fredy.policies_service.service;

import com.fredy.policies_service.dto.PolicyRuleConditionRequest;
import com.fredy.policies_service.dto.PolicyRuleRequest;
import com.fredy.policies_service.entity.PolicyRule;
import com.fredy.policies_service.entity.PolicyRuleCondition;
import com.fredy.policies_service.entity.PolicyVariable;
import com.fredy.policies_service.repository.PolicyVariableRepository;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Valida y construye las reglas de una versión de política antes de guardarlas. */
@Component
public class PolicyRuleFactory {

    static final int MAX_RULES = 50;
    static final int MAX_IN_VALUES = 50;
    private static final Set<String> NUMBER_OPERATORS = Set.of("LT", "LTE", "GT", "GTE", "EQ", "BETWEEN");
    private static final Set<String> TEXT_OPERATORS = Set.of("EQ", "IN", "NOT_IN");
    private static final Set<String> COMPARABLE_OPERATORS = Set.of("LT", "LTE", "GT", "GTE", "EQ");
    private static final Map<String, Set<String>> ACTIONS_BY_STAGE = Map.of(
            PolicyRule.ANALYSIS, Set.of(PolicyRule.RETURN_FOR_CORRECTION, PolicyRule.MANUAL_REVIEW),
            PolicyRule.APPROVAL, Set.of(PolicyRule.BLOCK, PolicyRule.REQUIRE_ROLE),
            PolicyRule.DISBURSEMENT, Set.of(PolicyRule.BLOCK));
    private static final Map<String, String> DEFAULT_ACTION = Map.of(
            PolicyRule.ANALYSIS, PolicyRule.RETURN_FOR_CORRECTION,
            PolicyRule.APPROVAL, PolicyRule.BLOCK,
            PolicyRule.DISBURSEMENT, PolicyRule.BLOCK);

    private final PolicyVariableRepository variables;

    public PolicyRuleFactory(PolicyVariableRepository variables) {
        this.variables = variables;
    }

    public List<PolicyRule> build(List<PolicyRuleRequest> requests) {
        if (requests.size() > MAX_RULES) {
            throw new IllegalArgumentException("Una política admite máximo " + MAX_RULES + " reglas");
        }
        Map<String, PolicyVariable> catalog = variables.findAll().stream()
                .collect(Collectors.toMap(PolicyVariable::getCode, Function.identity()));
        Set<String> codes = new HashSet<>();
        return requests.stream().map(request -> {
            if (!codes.add(request.code())) {
                throw new IllegalArgumentException("Código de regla repetido: " + request.code());
            }
            String stage = request.stage() == null ? PolicyRule.ANALYSIS : request.stage();
            String action = request.action() == null ? DEFAULT_ACTION.get(stage) : request.action();
            if (!ACTIONS_BY_STAGE.get(stage).contains(action)) {
                throw new IllegalArgumentException(request.code() + ": la acción " + action
                        + " no aplica en la etapa " + stage + "; permitidas: " + ACTIONS_BY_STAGE.get(stage));
            }
            boolean requiresRole = PolicyRule.REQUIRE_ROLE.equals(action);
            if (requiresRole == (request.requiredRole() == null || request.requiredRole().isBlank())) {
                throw new IllegalArgumentException(request.code()
                        + ": indique el rol requerido solo cuando la acción es REQUIRE_ROLE");
            }
            PolicyRule rule = new PolicyRule();
            rule.setCode(request.code());
            rule.setName(request.name().trim());
            rule.setMessage(request.message().trim());
            rule.setStage(stage);
            rule.setAction(action);
            rule.setRequiredRole(requiresRole ? request.requiredRole() : null);
            request.conditions().forEach(condition ->
                    rule.addCondition(condition(request.code(), stage, condition, catalog)));
            return rule;
        }).toList();
    }

    private PolicyRuleCondition condition(
            String ruleCode,
            String stage,
            PolicyRuleConditionRequest request,
            Map<String, PolicyVariable> catalog) {
        PolicyVariable variable = usableVariable(ruleCode, stage, request.variableCode(), catalog);
        boolean number = PolicyVariable.NUMBER.equals(variable.getDataType());
        if (!(number ? NUMBER_OPERATORS : TEXT_OPERATORS).contains(request.operator())) {
            throw new IllegalArgumentException(ruleCode + ": el operador " + request.operator()
                    + " no aplica a " + variable.getCode() + " (" + variable.getDataType() + ")");
        }
        boolean hasLiteral = request.literalValue() != null && !request.literalValue().isBlank();
        boolean hasReference = request.referenceCode() != null && !request.referenceCode().isBlank();
        boolean hasCompare = request.compareVariableCode() != null && !request.compareVariableCode().isBlank();
        if ((hasLiteral ? 1 : 0) + (hasReference ? 1 : 0) + (hasCompare ? 1 : 0) != 1) {
            throw new IllegalArgumentException(ruleCode
                    + ": indique exactamente un umbral: valor fijo, salario mínimo u otra variable");
        }

        PolicyRuleCondition condition = new PolicyRuleCondition();
        condition.setVariableCode(variable.getCode());
        condition.setOperator(request.operator());
        condition.setGroupIndex(request.groupIndex() == null ? 0 : request.groupIndex());
        if (hasReference) {
            if (!number || !PolicyRuleCondition.MINIMUM_WAGE_BASE.equals(request.referenceCode())
                    || !COMPARABLE_OPERATORS.contains(request.operator())) {
                throw new IllegalArgumentException(ruleCode + ": solo se admite MINIMUM_WAGE_BASE como"
                        + " referencia, en variables numéricas y con operadores de comparación");
            }
            condition.setReferenceCode(PolicyRuleCondition.MINIMUM_WAGE_BASE);
            condition.setMultiplier(request.multiplier() == null ? BigDecimal.ONE : request.multiplier());
            return condition;
        }
        if (hasCompare) {
            PolicyVariable other = usableVariable(ruleCode, stage, request.compareVariableCode(), catalog);
            if (!number || !PolicyVariable.NUMBER.equals(other.getDataType())
                    || !COMPARABLE_OPERATORS.contains(request.operator())) {
                throw new IllegalArgumentException(ruleCode
                        + ": la comparación entre variables solo aplica a variables numéricas con <, <=, >, >= o =");
            }
            if (other.getCode().equals(variable.getCode())) {
                throw new IllegalArgumentException(ruleCode + ": una variable no puede compararse consigo misma");
            }
            condition.setCompareVariableCode(other.getCode());
            condition.setMultiplier(request.multiplier());
            return condition;
        }
        if (request.multiplier() != null) {
            throw new IllegalArgumentException(ruleCode
                    + ": el multiplicador solo aplica al salario mínimo o a otra variable");
        }
        condition.setLiteralValue(literal(ruleCode, number, request.operator(), request.literalValue().trim()));
        return condition;
    }

    private static PolicyVariable usableVariable(
            String ruleCode, String stage, String code, Map<String, PolicyVariable> catalog) {
        PolicyVariable variable = catalog.get(code);
        if (variable == null) {
            throw new IllegalArgumentException(ruleCode + ": variable desconocida " + code);
        }
        if (!variable.isActive()) {
            throw new IllegalArgumentException(ruleCode + ": la variable " + code + " está inactiva");
        }
        if (!variable.availableIn(stage)) {
            throw new IllegalArgumentException(ruleCode + ": la variable " + code
                    + " no tiene valor en la etapa " + stage);
        }
        return variable;
    }

    private static String literal(String ruleCode, boolean number, String operator, String value) {
        if ("BETWEEN".equals(operator)) {
            List<String> bounds = Arrays.stream(value.split(",")).map(String::trim).toList();
            if (bounds.size() != 2) {
                throw new IllegalArgumentException(ruleCode + ": BETWEEN requiere 'mínimo,máximo'");
            }
            BigDecimal low = number(ruleCode, bounds.get(0));
            BigDecimal high = number(ruleCode, bounds.get(1));
            if (low.compareTo(high) > 0) {
                throw new IllegalArgumentException(ruleCode + ": en BETWEEN el mínimo no puede superar el máximo");
            }
            return low.toPlainString() + "," + high.toPlainString();
        }
        if (number) {
            return number(ruleCode, value).toPlainString();
        }
        if (!"IN".equals(operator) && !"NOT_IN".equals(operator)) {
            return value;
        }
        List<String> items = Arrays.stream(value.split(",")).map(String::trim).toList();
        if (items.isEmpty() || items.size() > MAX_IN_VALUES || items.stream().anyMatch(String::isEmpty)) {
            throw new IllegalArgumentException(ruleCode + ": la lista debe tener entre 1 y "
                    + MAX_IN_VALUES + " valores separados por coma, sin vacíos");
        }
        return String.join(",", items);
    }

    private static BigDecimal number(String ruleCode, String value) {
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(ruleCode + ": '" + value + "' no es un número válido");
        }
    }
}
