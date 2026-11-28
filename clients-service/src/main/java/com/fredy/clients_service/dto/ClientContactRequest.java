package com.fredy.clients_service.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

public record ClientContactRequest(
        @Email @Size(max = 255) String email,
        @Size(max = 30) String phone) {
}
