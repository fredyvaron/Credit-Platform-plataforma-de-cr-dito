package com.fredy.policies_service.entity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "reference_audit_events")
public class ReferenceAuditEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "entity_type", nullable = false, length = 30)
    private String entityType;

    @Column(name = "entity_key", nullable = false, length = 30)
    private String entityKey;

    @Column(nullable = false, length = 20)
    private String action;

    @Column(nullable = false, length = 100)
    private String actor;

    @Column(nullable = false, length = 1000)
    private String reason;

    @Column(name = "previous_value", length = 2000)
    private String previousValue;

    @Column(name = "new_value", nullable = false, length = 2000)
    private String newValue;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ReferenceAuditEvent() {
    }

    public ReferenceAuditEvent(
            String entityType,
            String entityKey,
            String action,
            String actor,
            String reason,
            String previousValue,
            String newValue,
            Instant createdAt) {
        this.entityType = entityType;
        this.entityKey = entityKey;
        this.action = action;
        this.actor = actor;
        this.reason = reason;
        this.previousValue = previousValue;
        this.newValue = newValue;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public String getEntityType() { return entityType; }
    public String getEntityKey() { return entityKey; }
    public String getAction() { return action; }
    public String getActor() { return actor; }
    public String getReason() { return reason; }
    public String getPreviousValue() { return previousValue; }
    public String getNewValue() { return newValue; }
    public Instant getCreatedAt() { return createdAt; }
}
