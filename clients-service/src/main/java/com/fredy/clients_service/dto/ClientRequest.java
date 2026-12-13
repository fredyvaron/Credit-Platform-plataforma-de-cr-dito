package com.fredy.clients_service.dto;

import com.fredy.clients_service.entity.ClientType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record ClientRequest(
        @Schema(example = "123456789") @NotBlank @Size(max = 255) String documentNumber,
        @Schema(example = "Ana Perez") @NotBlank @Size(max = 255) String fullName,
        @Schema(example = "ana.perez@example.com") @Email @Size(max = 255) String email,
        @Schema(example = "+573001234567") @Size(max = 30) String phone,
        @Schema(example = "1") @NotNull @Positive Long officeId,
        @Schema(example = "1990-05-10") @Past LocalDate birthDate,
        @Schema(example = "PERSONA_NATURAL") @NotNull ClientType clientType) {
}
