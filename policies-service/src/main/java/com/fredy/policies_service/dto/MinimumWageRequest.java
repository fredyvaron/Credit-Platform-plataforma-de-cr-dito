package com.fredy.policies_service.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record MinimumWageRequest(
        @NotNull @Min(2000) @Max(2100) Integer validYear,
        @NotBlank @Pattern(regexp = "ACTIVE|INACTIVE") String status,
        @NotNull @DecimalMin("0.01") @Digits(integer = 13, fraction = 2) BigDecimal baseSalary,
        @NotNull @DecimalMin("0.01") @Digits(integer = 13, fraction = 2) BigDecimal salaryWithTransport,
        @NotBlank @Size(max = 1000) String changeReason) {
}
