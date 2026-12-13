package com.fredy.risks_service.entity;

import jakarta.persistence.*;

/** Copia fija de una condición cumplida de una regla de etapa. */
@Entity
@Table(name = "stage_evaluation_results")
public class StageEvaluationResult {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "stage_evaluation_id", nullable = false)
    private Long stageEvaluationId;
    @Column(nullable = false)
    private Integer position;
    @Column(name = "rule_code", nullable = false, length = 40)
    private String ruleCode;
    @Column(name = "rule_name", nullable = false, length = 150)
    private String ruleName;
    @Column(name = "rule_message", nullable = false, length = 500)
    private String ruleMessage;
    @Column(name = "rule_action", nullable = false, length = 30)
    private String ruleAction;
    @Column(name = "required_role", length = 40)
    private String requiredRole;
    @Column(name = "variable_code", nullable = false, length = 40)
    private String variableCode;
    @Column(name = "variable_label", nullable = false, length = 150)
    private String variableLabel;
    @Column(nullable = false, length = 10)
    private String operator;
    @Column(nullable = false, length = 500)
    private String threshold;
    @Column(name = "actual_value", length = 100)
    private String actualValue;
    @Column(name = "compare_variable_code", length = 40)
    private String compareVariableCode;

    public Long getId() { return id; }
    public Long getStageEvaluationId() { return stageEvaluationId; }
    public void setStageEvaluationId(Long stageEvaluationId) { this.stageEvaluationId = stageEvaluationId; }
    public Integer getPosition() { return position; }
    public void setPosition(Integer position) { this.position = position; }
    public String getRuleCode() { return ruleCode; }
    public void setRuleCode(String ruleCode) { this.ruleCode = ruleCode; }
    public String getRuleName() { return ruleName; }
    public void setRuleName(String ruleName) { this.ruleName = ruleName; }
    public String getRuleMessage() { return ruleMessage; }
    public void setRuleMessage(String ruleMessage) { this.ruleMessage = ruleMessage; }
    public String getRuleAction() { return ruleAction; }
    public void setRuleAction(String ruleAction) { this.ruleAction = ruleAction; }
    public String getRequiredRole() { return requiredRole; }
    public void setRequiredRole(String requiredRole) { this.requiredRole = requiredRole; }
    public String getVariableCode() { return variableCode; }
    public void setVariableCode(String variableCode) { this.variableCode = variableCode; }
    public String getVariableLabel() { return variableLabel; }
    public void setVariableLabel(String variableLabel) { this.variableLabel = variableLabel; }
    public String getOperator() { return operator; }
    public void setOperator(String operator) { this.operator = operator; }
    public String getThreshold() { return threshold; }
    public void setThreshold(String threshold) { this.threshold = threshold; }
    public String getActualValue() { return actualValue; }
    public void setActualValue(String actualValue) { this.actualValue = actualValue; }
    public String getCompareVariableCode() { return compareVariableCode; }
    public void setCompareVariableCode(String compareVariableCode) { this.compareVariableCode = compareVariableCode; }
}
