package com.fredy.policies_service.dto;

import com.fredy.policies_service.entity.ReferenceAuditEvent;

import java.time.Instant;

public record ReferenceAuditResponse(
        Long id,
        String action,
        String actor,
        String reason,
        String previousValue,
        String newValue,
        Instant createdAt) {

    public static ReferenceAuditResponse from(ReferenceAuditEvent event) {
        return new ReferenceAuditResponse(
                event.getId(),
                event.getAction(),
                event.getActor(),
                event.getReason(),
                event.getPreviousValue(),
                event.getNewValue(),
                event.getCreatedAt());
    }
}
