package com.fredy.risks_service.entity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "risk_evaluations")
public class RiskEvaluation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long creditRequestId;
    /** Puntaje manual heredado (0-100). Ya no se registra: solo lo tienen evaluaciones manuales antiguas. */
    private Integer score;
    /** Motivo obligatorio de la decisión manual del analista. */
    @Column(name = "manual_reason", length = 500)
    private String manualReason;
    private String result;
    private String analystName;
    @Column(name = "risk_level", length = 20)
    private String riskLevel;
    @Column(name = "evaluation_key", unique = true, length = 100)
    private String evaluationKey;
    @Column(name = "input_hash", length = 64)
    private String inputHash;
    @Column(name = "policy_id")
    private Long policyId;
    @Column(name = "policy_revision")
    private Integer policyRevision;
    @Column(name = "bureau_score")
    private Integer bureauScore;
    @Column(name = "bureau_source", length = 20)
    private String bureauSource;
    @Column(name = "risk_group", length = 10)
    private String riskGroup;
    @Column(name = "applicant_age")
    private Integer applicantAge;
    @Column(name = "evaluated_at")
    private Instant evaluatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCreditRequestId() { return creditRequestId; }
    public void setCreditRequestId(Long creditRequestId) { this.creditRequestId = creditRequestId; }
    public Integer getScore() { return score; }
    public void setScore(Integer score) { this.score = score; }
    public String getManualReason() { return manualReason; }
    public void setManualReason(String manualReason) { this.manualReason = manualReason; }
    public String getResult() { return result; }
    public void setResult(String result) { this.result = result; }
    public String getAnalystName() { return analystName; }
    public void setAnalystName(String analystName) { this.analystName = analystName; }
    public String getRiskLevel() { return riskLevel; }
    public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }
    public String getEvaluationKey() { return evaluationKey; }
    public void setEvaluationKey(String evaluationKey) { this.evaluationKey = evaluationKey; }
    public String getInputHash() { return inputHash; }
    public void setInputHash(String inputHash) { this.inputHash = inputHash; }
    public Long getPolicyId() { return policyId; }
    public void setPolicyId(Long policyId) { this.policyId = policyId; }
    public Integer getPolicyRevision() { return policyRevision; }
    public void setPolicyRevision(Integer policyRevision) { this.policyRevision = policyRevision; }
    public Integer getBureauScore() { return bureauScore; }
    public void setBureauScore(Integer bureauScore) { this.bureauScore = bureauScore; }
    public String getBureauSource() { return bureauSource; }
    public void setBureauSource(String bureauSource) { this.bureauSource = bureauSource; }
    public String getRiskGroup() { return riskGroup; }
    public void setRiskGroup(String riskGroup) { this.riskGroup = riskGroup; }
    public Integer getApplicantAge() { return applicantAge; }
    public void setApplicantAge(Integer applicantAge) { this.applicantAge = applicantAge; }
    public Instant getEvaluatedAt() { return evaluatedAt; }
    public void setEvaluatedAt(Instant evaluatedAt) { this.evaluatedAt = evaluatedAt; }
}
