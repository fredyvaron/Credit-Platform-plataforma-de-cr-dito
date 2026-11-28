package com.fredy.clients_service.dto;

import com.fredy.clients_service.entity.ClientSegmentAudit;

import java.time.Instant;

public record ClientSegmentAuditResponse(
        Long id,
        Long clientId,
        String previousSegment,
        String newSegment,
        String changedBy,
        String reason,
        Instant changedAt) {

    public static ClientSegmentAuditResponse from(ClientSegmentAudit audit) {
        return new ClientSegmentAuditResponse(
                audit.getId(),
                audit.getClientId(),
                audit.getPreviousSegment(),
                audit.getNewSegment().name(),
                audit.getChangedBy(),
                audit.getReason(),
                audit.getChangedAt());
    }
}
