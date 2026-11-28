package com.fredy.clients_service.dto;

import com.fredy.clients_service.entity.ClientSegment;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ClientSegmentRequest(
        @NotNull ClientSegment segment,
        @NotBlank @Size(max = 1000) String reason) {
}
