package com.fredy.employees_service.dto;

import com.fredy.employees_service.entity.Employee;
import com.fredy.employees_service.entity.EmployeeRole;

import java.time.Instant;

public record EmployeeResponse(
        Long id,
        String documentNumber,
        String fullName,
        EmployeeRole role,
        String branchName,
        Long officeId,
        String officeCode,
        boolean active,
        String deactivatedBy,
        Instant deactivatedAt) {

    public static EmployeeResponse from(Employee employee) {
        return new EmployeeResponse(
                employee.getId(),
                employee.getDocumentNumber(),
                employee.getFullName(),
                employee.getRole(),
                employee.getBranchName(),
                employee.getOfficeId(),
                employee.getOfficeCode(),
                employee.isActive(),
                employee.getDeactivatedBy(),
                employee.getDeactivatedAt());
    }
}
