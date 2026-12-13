package com.fredy.policies_service.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Regla de una etapa. Acciones: en ANALYSIS, RETURN_FOR_CORRECTION o MANUAL_REVIEW; en APPROVAL,
 * BLOCK o REQUIRE_ROLE (con requiredRole); en DISBURSEMENT, BLOCK. Sin etapa se asume ANALYSIS.
 */
public record PolicyRuleRequest(
        @NotBlank @Pattern(regexp = "[A-Z0-9_]{3,40}") String code,
        @NotBlank @Size(max = 150) String name,
        @NotBlank @Size(max = 500) String message,
        @Pattern(regexp = "RETURN_FOR_CORRECTION|MANUAL_REVIEW|BLOCK|REQUIRE_ROLE") String action,
        @NotEmpty @Size(max = 10) List<@Valid PolicyRuleConditionRequest> conditions,
        @Pattern(regexp = "ANALYSIS|APPROVAL|DISBURSEMENT") String stage,
        @Pattern(regexp = "GERENTE_RIESGO|ANALISTA_RIESGOS|GERENTE_SUCURSAL") String requiredRole) {

    public PolicyRuleRequest(
            String code, String name, String message, String action, List<PolicyRuleConditionRequest> conditions) {
        this(code, name, message, action, conditions, null, null);
    }
}
