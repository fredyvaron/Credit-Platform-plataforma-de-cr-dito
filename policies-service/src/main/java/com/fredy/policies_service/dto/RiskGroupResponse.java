package com.fredy.policies_service.dto;

import com.fredy.policies_service.entity.RiskGroup;

import java.time.Instant;

public record RiskGroupResponse(
        String code,
        String name,
        Integer minScore,
        Integer maxScore,
        String riskLevel,
        String decision,
        String status,
        String updatedBy,
        Instant updatedAt) {

    public static RiskGroupResponse from(RiskGroup group) {
        return new RiskGroupResponse(
                group.getCode(),
                group.getName(),
                group.getMinScore(),
                group.getMaxScore(),
                group.getRiskLevel(),
                group.getDecision(),
                group.getStatus(),
                group.getUpdatedBy() == null ? group.getCreatedBy() : group.getUpdatedBy(),
                group.getUpdatedAt() == null ? group.getCreatedAt() : group.getUpdatedAt());
    }
}
