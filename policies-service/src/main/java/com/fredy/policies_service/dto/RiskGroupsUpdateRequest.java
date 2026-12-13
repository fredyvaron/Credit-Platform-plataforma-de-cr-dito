package com.fredy.policies_service.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record RiskGroupsUpdateRequest(
        @NotEmpty @Size(max = 20) List<@Valid RiskGroupRequest> groups,
        @NotBlank @Size(max = 1000) String changeReason) {
}
