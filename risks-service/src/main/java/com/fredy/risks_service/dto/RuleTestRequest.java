package com.fredy.risks_service.dto;

import com.fredy.risks_service.client.PolicyRulesSnapshot;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;

/**
 * Prueba de una regla con datos de ejemplo escritos por el usuario. No consulta el buró ni guarda
 * nada; los umbrales con salario mínimo llegan ya resueltos desde la pantalla.
 */
public record RuleTestRequest(
        @NotNull PolicyRulesSnapshot.Rule rule,
        @Size(max = 50) List<PolicyRulesSnapshot.DerivedVariable> derivedVariables,
        @NotEmpty @Size(max = 100) Map<String, @Size(max = 100) String> facts) {
}
