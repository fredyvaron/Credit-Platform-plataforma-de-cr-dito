package com.fredy.offices_service.dto;

import com.fredy.offices_service.entity.OfficeRiskLevel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record OfficeRequest(
        @NotBlank @Size(max = 50) String code,
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Size(max = 255) String address,
        @NotBlank @Size(max = 30) String phone,
        @NotBlank @Size(max = 120) String municipality,
        @NotBlank @Size(max = 120) String department,
        @NotBlank @Pattern(regexp = "\\d{5}") String daneCode,
        @NotBlank @Size(max = 255) String managerName,
        @NotNull OfficeRiskLevel riskLevel) {
}
