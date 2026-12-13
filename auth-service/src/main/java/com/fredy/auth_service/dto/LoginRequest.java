package com.fredy.auth_service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @Schema(example = "asesor") @NotBlank String username,
        @Schema(example = "PasswordSeguro123!") @NotBlank String password) {}
