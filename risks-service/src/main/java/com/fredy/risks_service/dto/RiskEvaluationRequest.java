package com.fredy.risks_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Decisión manual del analista: resultado y motivo, sin puntaje (las decisiones salen del buró y del grupo). */
public record RiskEvaluationRequest(
        @NotNull @Positive Long creditRequestId,
        @NotBlank @Pattern(regexp = "APPROVED|MANUAL_REVIEW|REJECTED") String result,
        @NotBlank @Size(min = 10, max = 500, message = "El motivo debe tener entre 10 y 500 caracteres") String reason) {
}
