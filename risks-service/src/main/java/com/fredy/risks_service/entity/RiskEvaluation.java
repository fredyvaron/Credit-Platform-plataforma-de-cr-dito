package com.fredy.risks_service.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "risk_evaluations")
public class RiskEvaluation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long creditRequestId;
    private Integer score;
    private String result;
    private String analystName;
    @Column(name = "risk_level", length = 20)
    private String riskLevel;
    @Column(name = "evaluation_key", unique = true, length = 100)
    private String evaluationKey;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCreditRequestId() { return creditRequestId; }
    public void setCreditRequestId(Long creditRequestId) { this.creditRequestId = creditRequestId; }
    public Integer getScore() { return score; }
    public void setScore(Integer score) { this.score = score; }
    public String getResult() { return result; }
    public void setResult(String result) { this.result = result; }
    public String getAnalystName() { return analystName; }
    public void setAnalystName(String analystName) { this.analystName = analystName; }
    public String getRiskLevel() { return riskLevel; }
    public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }
    public String getEvaluationKey() { return evaluationKey; }
    public void setEvaluationKey(String evaluationKey) { this.evaluationKey = evaluationKey; }
}
