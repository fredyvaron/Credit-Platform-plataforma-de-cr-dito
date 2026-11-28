package com.fredy.offices_service.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record OrganizationProfileRequest(
        @NotBlank @Size(max = 255) String legalName,
        @Size(max = 255) String tradeName,
        @NotBlank @Size(max = 30) @Pattern(regexp = "\\d{6,10}-?\\d?")
        String nit,
        @NotBlank @Size(max = 255) String address,
        @NotBlank @Size(max = 120) String municipality,
        @NotBlank @Size(max = 120) String department,
        @Size(max = 30) String phone,
        @Size(max = 255) @Pattern(regexp = "^[^@]+@[^@]+\\.[^@]+$")
        String email,
        @Size(max = 255) String website,
        @NotEmpty @Valid List<OrganizationScheduleRequest> schedules) {
}
