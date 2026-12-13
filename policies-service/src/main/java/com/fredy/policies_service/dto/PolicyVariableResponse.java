package com.fredy.policies_service.dto;

import com.fredy.policies_service.entity.PolicyVariable;

import java.time.Instant;
import java.util.List;

public record PolicyVariableResponse(
        String code,
        String label,
        String dataType,
        String sourceType,
        String expression,
        List<String> stages,
        String status,
        String description,
        String updatedBy,
        Instant updatedAt) {

    public static PolicyVariableResponse from(PolicyVariable variable) {
        return new PolicyVariableResponse(
                variable.getCode(),
                variable.getLabel(),
                variable.getDataType(),
                variable.getSourceType(),
                variable.getExpression(),
                variable.stageList(),
                variable.getStatus(),
                variable.getDescription(),
                variable.getUpdatedBy(),
                variable.getUpdatedAt());
    }
}
