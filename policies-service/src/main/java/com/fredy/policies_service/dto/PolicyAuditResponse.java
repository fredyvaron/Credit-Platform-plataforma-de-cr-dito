package com.fredy.policies_service.dto;

import com.fredy.policies_service.entity.PolicyAuditEvent;

import java.time.Instant;

public record PolicyAuditResponse(
        Long id,
        Long policyId,
        Integer version,
        String action,
        String actor,
        String reason,
        Instant createdAt) {

    public static PolicyAuditResponse from(PolicyAuditEvent event) {
        return new PolicyAuditResponse(
                event.getId(),
                event.getPolicyId(),
                event.getVersion(),
                event.getAction(),
                event.getActor(),
                event.getReason(),
                event.getCreatedAt());
    }
}
