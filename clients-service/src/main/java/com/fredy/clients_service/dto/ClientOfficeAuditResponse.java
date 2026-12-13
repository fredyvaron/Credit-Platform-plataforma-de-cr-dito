package com.fredy.clients_service.dto;

import com.fredy.clients_service.entity.ClientOfficeAudit;

import java.time.Instant;

public record ClientOfficeAuditResponse(
        Long id, Long previousOfficeId, Long newOfficeId, String changedBy, String reason, Instant changedAt) {

    public static ClientOfficeAuditResponse from(ClientOfficeAudit audit) {
        return new ClientOfficeAuditResponse(
                audit.getId(),
                audit.getPreviousOfficeId(),
                audit.getNewOfficeId(),
                audit.getChangedBy(),
                audit.getReason(),
                audit.getChangedAt());
    }
}
