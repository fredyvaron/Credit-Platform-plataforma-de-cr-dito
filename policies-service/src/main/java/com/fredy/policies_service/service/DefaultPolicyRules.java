package com.fredy.policies_service.service;

import com.fredy.policies_service.dto.PolicyRuleConditionRequest;
import com.fredy.policies_service.dto.PolicyRuleRequest;

import java.util.List;

/**
 * Reglas con las que nace la primera versión de la política cuando no se envían reglas.
 * Son las mismas que cargan las migraciones 012 y 013 en instalaciones existentes.
 */
public final class DefaultPolicyRules {

    public static final List<PolicyRuleRequest> RULES = List.of(
            new PolicyRuleRequest(
                    "AGE_MIN_18",
                    "Edad mínima del solicitante",
                    "El solicitante debe tener al menos 18 años. Verifique la fecha de nacimiento registrada.",
                    "RETURN_FOR_CORRECTION",
                    List.of(
                            new PolicyRuleConditionRequest("CLIENT_TYPE", "EQ", "PERSONA_NATURAL", null, null),
                            new PolicyRuleConditionRequest("APPLICANT_AGE", "LT", "18", null, null))),
            new PolicyRuleRequest(
                    "GR_LOW_INCOME",
                    "Grupo de riesgo con ingreso bajo",
                    "Cliente en grupo de riesgo GR0, GR4, GR5, GR6 o GR7 con ingreso inferior a 1 salario mínimo. "
                            + "Verifique el ingreso declarado.",
                    "RETURN_FOR_CORRECTION",
                    List.of(
                            new PolicyRuleConditionRequest("RISK_GROUP", "IN", "GR0,GR4,GR5,GR6,GR7", null, null),
                            new PolicyRuleConditionRequest(
                                    "MONTHLY_INCOME", "LT", null, "MINIMUM_WAGE_BASE", java.math.BigDecimal.ONE))));

    private DefaultPolicyRules() {
    }
}
