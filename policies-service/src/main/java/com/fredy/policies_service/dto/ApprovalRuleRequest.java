package com.fredy.policies_service.dto;

import com.fredy.policies_service.entity.RiskLevel;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ApprovalRuleRequest(
        @NotNull @DecimalMin("0.00") BigDecimal minAmount,
        @DecimalMin("0.00") BigDecimal maxAmount,
        @Size(max = 50) String officeCode,
        RiskLevel officeRiskLevel,
        RiskLevel clientRiskLevel,
        @NotBlank @Pattern(regexp = "GERENTE_SUCURSAL|ANALISTA_RIESGOS|GERENTE_RIESGO")
        String requiredRole,
        Boolean officeScoped,
        @Min(0) Integer priority,
        Boolean active) {
}
