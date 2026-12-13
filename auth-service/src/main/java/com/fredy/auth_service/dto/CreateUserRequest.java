package com.fredy.auth_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
        @NotNull @Positive Long employeeId,
        @Size(max = 100) String username,
        @NotBlank @Size(min = 12, max = 72) String temporaryPassword) {
}
