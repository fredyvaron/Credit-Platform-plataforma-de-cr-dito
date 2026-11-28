package com.fredy.employees_service.dto;

import com.fredy.employees_service.entity.EmployeeRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record EmployeeRequest(
        @NotBlank @Size(max = 255) String documentNumber,
        @NotBlank @Size(max = 255) String fullName,
        @NotNull EmployeeRole role,
        @Size(max = 255) String branchName,
        @NotNull @Positive Long officeId) {
}
