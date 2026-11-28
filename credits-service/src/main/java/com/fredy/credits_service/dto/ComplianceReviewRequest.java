package com.fredy.credits_service.dto;

import com.fredy.credits_service.entity.ComplianceDecision;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ComplianceReviewRequest(
        @NotNull ComplianceDecision decision,
        @Size(max = 1000) String notes) {
}
