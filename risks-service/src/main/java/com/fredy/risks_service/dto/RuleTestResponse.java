package com.fredy.risks_service.dto;

import java.util.List;
import java.util.Map;

/** fired: la regla se dispararía. facts incluye los valores calculados de las variables derivadas. */
public record RuleTestResponse(boolean fired, Map<String, String> facts, List<ConditionResult> conditions) {

    public record ConditionResult(
            Integer groupIndex,
            String variableCode,
            String operator,
            String threshold,
            String actualValue,
            boolean matched) {
    }
}
