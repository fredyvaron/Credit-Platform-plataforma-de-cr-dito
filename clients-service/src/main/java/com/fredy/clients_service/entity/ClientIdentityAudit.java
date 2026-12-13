package com.fredy.clients_service.entity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "client_identity_audit")
public class ClientIdentityAudit {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "client_id", nullable = false)
    private Long clientId;

    @Column(name = "previous_value", nullable = false, length = 200)
    private String previousValue;

    @Column(name = "new_value", nullable = false, length = 200)
    private String newValue;

    @Column(name = "changed_by", nullable = false, length = 255)
    private String changedBy;

    @Column(nullable = false, length = 1000)
    private String reason;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    protected ClientIdentityAudit() {
    }

    public ClientIdentityAudit(
            Long clientId, String previousValue, String newValue, String changedBy, String reason, Instant changedAt) {
        this.clientId = clientId;
        this.previousValue = previousValue;
        this.newValue = newValue;
        this.changedBy = changedBy;
        this.reason = reason;
        this.changedAt = changedAt;
    }

    public Long getId() { return id; }
    public Long getClientId() { return clientId; }
    public String getPreviousValue() { return previousValue; }
    public String getNewValue() { return newValue; }
    public String getChangedBy() { return changedBy; }
    public String getReason() { return reason; }
    public Instant getChangedAt() { return changedAt; }
}
