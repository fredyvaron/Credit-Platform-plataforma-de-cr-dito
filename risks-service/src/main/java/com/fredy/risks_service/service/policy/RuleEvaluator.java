package com.fredy.risks_service.service.policy;

import com.fredy.risks_service.client.PolicyRulesSnapshot;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Aplica las reglas: una regla se dispara si TODAS las condiciones de ALGUNO de sus grupos se
 * cumplen. Un dato ausente (por ejemplo, la edad de una persona jurídica) hace falsa la condición.
 */
@Component
public class RuleEvaluator {

    /** threshold es el valor efectivo comparado; en comparaciones entre variables, el de la otra variable. */
    public record FiredCondition(PolicyRulesSnapshot.Condition condition, String actualValue, String threshold) {
    }

    /** conditions son las del primer grupo que se cumplió completo. */
    public record FiredRule(PolicyRulesSnapshot.Rule rule, List<FiredCondition> conditions) {
    }

    public List<FiredRule> evaluate(List<PolicyRulesSnapshot.Rule> rules, Map<String, String> facts) {
        return rules.stream()
                .map(rule -> fire(rule, facts))
                .flatMap(Optional::stream)
                .toList();
    }

    /** Resultado de cada condición, para la prueba de una regla con datos de ejemplo. */
    public record ConditionCheck(
            PolicyRulesSnapshot.Condition condition, String actualValue, String threshold, boolean matched) {
    }

    public List<ConditionCheck> explain(PolicyRulesSnapshot.Rule rule, Map<String, String> facts) {
        return rule.conditions().stream()
                .map(condition -> new ConditionCheck(condition, facts.get(condition.variableCode()),
                        threshold(condition, facts), matches(condition, facts)))
                .toList();
    }

    /** Agrega a los hechos el valor de cada variable derivada; si falta un dato o divide por cero, queda ausente. */
    public Map<String, String> withDerived(
            Map<String, String> facts, List<PolicyRulesSnapshot.DerivedVariable> derived) {
        Map<String, String> result = new LinkedHashMap<>(facts);
        Map<String, BigDecimal> numbers = new HashMap<>();
        facts.forEach((code, value) -> number(value).ifPresent(number -> numbers.put(code, number)));
        for (PolicyRulesSnapshot.DerivedVariable variable : derived) {
            BigDecimal value = ArithmeticExpression.parse(variable.expression()).evaluate(numbers);
            result.put(variable.code(), value == null
                    ? null
                    : value.setScale(4, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString());
        }
        return result;
    }

    private static Optional<FiredRule> fire(PolicyRulesSnapshot.Rule rule, Map<String, String> facts) {
        if (rule.conditions() == null || rule.conditions().isEmpty()) {
            return Optional.empty();
        }
        Map<Integer, List<PolicyRulesSnapshot.Condition>> groups = rule.conditions().stream()
                .collect(Collectors.groupingBy(PolicyRulesSnapshot.Condition::group, TreeMap::new, Collectors.toList()));
        for (List<PolicyRulesSnapshot.Condition> group : groups.values()) {
            if (group.stream().allMatch(condition -> matches(condition, facts))) {
                return Optional.of(new FiredRule(rule, group.stream()
                        .map(condition -> new FiredCondition(
                                condition, facts.get(condition.variableCode()), threshold(condition, facts)))
                        .toList()));
            }
        }
        return Optional.empty();
    }

    /** Umbral efectivo; null si depende de otra variable sin valor. */
    static String threshold(PolicyRulesSnapshot.Condition condition, Map<String, String> facts) {
        if (condition.compareVariableCode() == null) {
            return condition.threshold();
        }
        return number(facts.get(condition.compareVariableCode()))
                .map(other -> condition.multiplier() == null ? other : other.multiply(condition.multiplier()))
                .map(value -> value.stripTrailingZeros().toPlainString())
                .orElse(null);
    }

    static boolean matches(PolicyRulesSnapshot.Condition condition, Map<String, String> facts) {
        String actual = facts.get(condition.variableCode());
        String threshold = threshold(condition, facts);
        if (actual == null || threshold == null) {
            return false;
        }
        if ("NUMBER".equals(condition.dataType())) {
            Optional<BigDecimal> value = number(actual);
            if (value.isEmpty()) {
                return false;
            }
            if ("BETWEEN".equals(condition.operator())) {
                String[] bounds = threshold.split(",");
                return value.get().compareTo(new BigDecimal(bounds[0].trim())) >= 0
                        && value.get().compareTo(new BigDecimal(bounds[1].trim())) <= 0;
            }
            int comparison = value.get().compareTo(new BigDecimal(threshold));
            return switch (condition.operator()) {
                case "LT" -> comparison < 0;
                case "LTE" -> comparison <= 0;
                case "GT" -> comparison > 0;
                case "GTE" -> comparison >= 0;
                case "EQ" -> comparison == 0;
                default -> throw new IllegalArgumentException("Operador numérico no soportado: " + condition.operator());
            };
        }
        return switch (condition.operator()) {
            case "EQ" -> actual.equals(threshold);
            case "IN" -> list(threshold).contains(actual);
            case "NOT_IN" -> !list(threshold).contains(actual);
            default -> throw new IllegalArgumentException("Operador de texto no soportado: " + condition.operator());
        };
    }

    private static List<String> list(String value) {
        return Arrays.stream(value.split(",")).map(String::trim).toList();
    }

    private static Optional<BigDecimal> number(String value) {
        if (value == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(new BigDecimal(value));
        } catch (NumberFormatException exception) {
            return Optional.empty();
        }
    }
}
