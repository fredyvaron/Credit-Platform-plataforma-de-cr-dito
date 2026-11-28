package com.fredy.policies_service.dto;

import com.fredy.policies_service.entity.RiskLevel;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ApprovalRuleLookupRequest(
        @NotNull @DecimalMin("0.01") BigDecimal amount,
        @NotBlank @Size(max = 50) String officeCode,
        @NotNull RiskLevel officeRiskLevel,
        @NotNull RiskLevel clientRiskLevel) {
}
