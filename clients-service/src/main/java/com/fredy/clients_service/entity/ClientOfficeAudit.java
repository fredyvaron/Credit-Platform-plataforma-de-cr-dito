package com.fredy.clients_service.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "client_office_audit")
public class ClientOfficeAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "client_id", nullable = false)
    private Long clientId;

    @Column(name = "previous_office_id")
    private Long previousOfficeId;

    @Column(name = "new_office_id", nullable = false)
    private Long newOfficeId;

    @Column(name = "changed_by", nullable = false, length = 255)
    private String changedBy;

    @Column(nullable = false, length = 1000)
    private String reason;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    protected ClientOfficeAudit() {
    }

    public ClientOfficeAudit(
            Long clientId, Long previousOfficeId, Long newOfficeId, String changedBy, String reason, Instant changedAt) {
        this.clientId = clientId;
        this.previousOfficeId = previousOfficeId;
        this.newOfficeId = newOfficeId;
        this.changedBy = changedBy;
        this.reason = reason;
        this.changedAt = changedAt;
    }

    public Long getId() { return id; }
    public Long getClientId() { return clientId; }
    public Long getPreviousOfficeId() { return previousOfficeId; }
    public Long getNewOfficeId() { return newOfficeId; }
    public String getChangedBy() { return changedBy; }
    public String getReason() { return reason; }
    public Instant getChangedAt() { return changedAt; }
}
