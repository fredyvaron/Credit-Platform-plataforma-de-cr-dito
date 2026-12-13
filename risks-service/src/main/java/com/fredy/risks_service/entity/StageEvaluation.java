package com.fredy.risks_service.entity;

import jakarta.persistence.*;

import java.time.Instant;

/** Resultado de las reglas de aprobación o desembolso de una solicitud. */
@Entity
@Table(name = "stage_evaluations")
public class StageEvaluation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "credit_request_id", nullable = false)
    private Long creditRequestId;
    @Column(nullable = false, length = 20)
    private String stage;
    /** PASS, BLOCK o REQUIRE_ROLE. */
    @Column(nullable = false, length = 20)
    private String outcome;
    /** Roles separados por coma cuando el resultado es REQUIRE_ROLE. */
    @Column(name = "required_roles", length = 500)
    private String requiredRoles;
    @Column(name = "policy_id")
    private Long policyId;
    @Column(name = "policy_revision")
    private Integer policyRevision;
    @Column(name = "risk_group", length = 10)
    private String riskGroup;
    @Column(name = "bureau_score")
    private Integer bureauScore;
    @Column(name = "requested_by", nullable = false, length = 100)
    private String requestedBy;
    @Column(name = "requested_role", nullable = false, length = 40)
    private String requestedRole;
    @Column(name = "evaluated_at", nullable = false)
    private Instant evaluatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCreditRequestId() { return creditRequestId; }
    public void setCreditRequestId(Long creditRequestId) { this.creditRequestId = creditRequestId; }
    public String getStage() { return stage; }
    public void setStage(String stage) { this.stage = stage; }
    public String getOutcome() { return outcome; }
    public void setOutcome(String outcome) { this.outcome = outcome; }
    public String getRequiredRoles() { return requiredRoles; }
    public void setRequiredRoles(String requiredRoles) { this.requiredRoles = requiredRoles; }
    public Long getPolicyId() { return policyId; }
    public void setPolicyId(Long policyId) { this.policyId = policyId; }
    public Integer getPolicyRevision() { return policyRevision; }
    public void setPolicyRevision(Integer policyRevision) { this.policyRevision = policyRevision; }
    public String getRiskGroup() { return riskGroup; }
    public void setRiskGroup(String riskGroup) { this.riskGroup = riskGroup; }
    public Integer getBureauScore() { return bureauScore; }
    public void setBureauScore(Integer bureauScore) { this.bureauScore = bureauScore; }
    public String getRequestedBy() { return requestedBy; }
    public void setRequestedBy(String requestedBy) { this.requestedBy = requestedBy; }
    public String getRequestedRole() { return requestedRole; }
    public void setRequestedRole(String requestedRole) { this.requestedRole = requestedRole; }
    public Instant getEvaluatedAt() { return evaluatedAt; }
    public void setEvaluatedAt(Instant evaluatedAt) { this.evaluatedAt = evaluatedAt; }
}
