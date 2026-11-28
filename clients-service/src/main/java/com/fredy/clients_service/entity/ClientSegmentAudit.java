package com.fredy.clients_service.entity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "client_segment_audit")
public class ClientSegmentAudit {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "client_id", nullable = false)
    private Long clientId;

    @Column(name = "previous_segment", nullable = false, length = 255)
    private String previousSegment;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_segment", nullable = false, length = 20)
    private ClientSegment newSegment;

    @Column(name = "changed_by", nullable = false, length = 255)
    private String changedBy;

    @Column(nullable = false, length = 1000)
    private String reason;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    protected ClientSegmentAudit() {}

    public ClientSegmentAudit(
            Long clientId,
            String previousSegment,
            ClientSegment newSegment,
            String changedBy,
            String reason,
            Instant changedAt) {
        this.clientId = clientId;
        this.previousSegment = previousSegment;
        this.newSegment = newSegment;
        this.changedBy = changedBy;
        this.reason = reason;
        this.changedAt = changedAt;
    }

    public Long getId() { return id; }
    public Long getClientId() { return clientId; }
    public String getPreviousSegment() { return previousSegment; }
    public ClientSegment getNewSegment() { return newSegment; }
    public String getChangedBy() { return changedBy; }
    public String getReason() { return reason; }
    public Instant getChangedAt() { return changedAt; }
}
