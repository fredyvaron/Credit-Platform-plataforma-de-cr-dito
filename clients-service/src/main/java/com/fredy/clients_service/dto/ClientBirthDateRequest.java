package com.fredy.clients_service.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;

import java.time.LocalDate;

public record ClientBirthDateRequest(@NotNull @Past LocalDate birthDate) {
}
