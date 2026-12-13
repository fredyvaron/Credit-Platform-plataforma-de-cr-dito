package com.fredy.clients_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Traslado de un cliente a otra oficina: solo GERENTE_RIESGO, con motivo auditado. */
public record ClientOfficeRequest(
        @NotNull @Positive Long officeId,
        @NotBlank @Size(max = 1000) String reason) {
}
