package com.fredy.auth_service.client;

public record EmployeeInfo(
        Long id,
        String documentNumber,
        String fullName,
        String role,
        String branchName,
        Long officeId,
        String officeCode,
        boolean active) {
}
