package com.fredy.clients_service.dto;

import com.fredy.clients_service.entity.ClientType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** Corrección de identidad por GERENTE_RIESGO: tipo de cliente y fecha de nacimiento, con motivo. */
public record ClientIdentityRequest(
        @NotNull ClientType clientType,
        @Past LocalDate birthDate,
        @NotBlank @Size(max = 1000) String reason) {
}
