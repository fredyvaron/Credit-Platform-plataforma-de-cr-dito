package com.fredy.policies_service.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Umbral, uno de tres: literalValue; referenceCode MINIMUM_WAGE_BASE × multiplier (1 si se omite);
 * o compareVariableCode, otra variable × multiplier opcional. Las condiciones con el mismo
 * groupIndex se unen con Y; los grupos, con O.
 */
public record PolicyRuleConditionRequest(
        @NotBlank @Size(max = 40) String variableCode,
        @NotBlank @Pattern(regexp = "LT|LTE|GT|GTE|EQ|IN|NOT_IN|BETWEEN") String operator,
        @Size(max = 500) String literalValue,
        @Size(max = 40) String referenceCode,
        @DecimalMin("0.0001") @DecimalMax("1000") BigDecimal multiplier,
        @Min(0) @Max(9) Integer groupIndex,
        @Size(max = 40) String compareVariableCode) {

    public PolicyRuleConditionRequest(
            String variableCode, String operator, String literalValue, String referenceCode, BigDecimal multiplier) {
        this(variableCode, operator, literalValue, referenceCode, multiplier, null, null);
    }
}
