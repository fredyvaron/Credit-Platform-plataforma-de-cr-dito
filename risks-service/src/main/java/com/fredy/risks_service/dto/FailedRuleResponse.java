package com.fredy.risks_service.dto;

/** action: RETURN_FOR_CORRECTION o MANUAL_REVIEW. */
public record FailedRuleResponse(String code, String name, String message, String action) {
}
