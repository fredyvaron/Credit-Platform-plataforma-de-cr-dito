package com.fredy.auth_service.dto;

public record ResetPasswordRequest(
        @jakarta.validation.constraints.NotBlank
        @jakarta.validation.constraints.Size(min = 12, max = 72) String temporaryPassword) {
}
