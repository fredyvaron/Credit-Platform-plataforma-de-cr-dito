package com.fredy.credits_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RejectCreditRequest(
        @NotBlank @Size(max = 1000) String reason) {
}
