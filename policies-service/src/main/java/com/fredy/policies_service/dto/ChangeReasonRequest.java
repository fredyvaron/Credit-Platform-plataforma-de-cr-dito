package com.fredy.policies_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Motivo obligatorio para operaciones sin más datos, como eliminar una variable. */
public record ChangeReasonRequest(@NotBlank @Size(max = 1000) String changeReason) {
}
