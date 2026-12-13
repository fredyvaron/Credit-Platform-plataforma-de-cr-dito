package com.fredy.auth_service.dto;

import com.fredy.auth_service.entity.AppUser;

public record UserResponse(
        Long id,
        String username,
        String role,
        String officeCode,
        Long officeId,
        Long employeeId,
        boolean enabled,
        boolean mustChangePassword) {

    public static UserResponse from(AppUser user) {
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getRole(),
                user.getOfficeCode(),
                user.getOfficeId(),
                user.getEmployeeId(),
                user.isEnabled(),
                user.isMustChangePassword());
    }
}
