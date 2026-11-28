package com.fredy.offices_service.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record OrganizationScheduleRequest(
        @NotNull @Min(1) @Max(7) Integer dayOfWeek,
        @NotBlank @Pattern(regexp = "\\d{2}:\\d{2}") String openingTime,
        @NotBlank @Pattern(regexp = "\\d{2}:\\d{2}") String closingTime,
        boolean active) {
}
