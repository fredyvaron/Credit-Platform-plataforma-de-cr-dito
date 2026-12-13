package com.fredy.clients_service.dto;

import com.fredy.clients_service.entity.ClientIdentityAudit;

import java.time.Instant;

public record ClientIdentityAuditResponse(
        Long id, String previousValue, String newValue, String changedBy, String reason, Instant changedAt) {

    public static ClientIdentityAuditResponse from(ClientIdentityAudit audit) {
        return new ClientIdentityAuditResponse(
                audit.getId(),
                audit.getPreviousValue(),
                audit.getNewValue(),
                audit.getChangedBy(),
                audit.getReason(),
                audit.getChangedAt());
    }
}
