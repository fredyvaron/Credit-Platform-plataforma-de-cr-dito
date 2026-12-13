package com.fredy.auth_service.dto;

public record LoginResponse(
        String token,
        String role,
        String officeCode,
        boolean mustChangePassword) {
}
