package com.fredy.policies_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Alta o edición de una variable. Desde la interfaz solo se crean variables DERIVED (fórmula);
 * las REQUEST y PROVIDER las crea desarrollo y aquí solo se edita su nombre, descripción y etapas.
 */
public record PolicyVariableRequest(
        @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{2,39}") String code,
        @NotBlank @Size(max = 150) String label,
        @Size(max = 1000) String expression,
        @NotEmpty List<@Pattern(regexp = "ANALYSIS|APPROVAL|DISBURSEMENT") String> stages,
        @Size(max = 500) String description,
        @Pattern(regexp = "ACTIVE|INACTIVE") String status,
        @NotBlank @Size(max = 1000) String changeReason) {
}
