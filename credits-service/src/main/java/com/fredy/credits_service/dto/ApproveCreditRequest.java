package com.fredy.credits_service.dto;

import jakarta.validation.constraints.Size;

public record ApproveCreditRequest(@Size(max = 500) String reason) {
}
