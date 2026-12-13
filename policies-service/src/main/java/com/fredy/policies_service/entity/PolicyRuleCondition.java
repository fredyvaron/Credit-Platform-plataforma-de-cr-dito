package com.fredy.policies_service.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;

/** Condición: variable, operador y umbral (literal o valor de referencia × multiplicador). */
@Entity
@Table(name = "policy_rule_conditions")
public class PolicyRuleCondition {
    public static final String MINIMUM_WAGE_BASE = "MINIMUM_WAGE_BASE";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rule_id", nullable = false)
    private PolicyRule rule;

    @Column(nullable = false)
    private Integer position;

    @Column(name = "variable_code", nullable = false, length = 40)
    private String variableCode;

    @Column(nullable = false, length = 10)
    private String operator;
    /** Condiciones con el mismo grupo se unen con Y; los grupos entre sí, con O. */
    @Column(name = "group_index", nullable = false)
    private Integer groupIndex = 0;
    @Column(name = "compare_variable_code", length = 40)
    private String compareVariableCode;

    @Column(name = "literal_value", length = 500)
    private String literalValue;

    @Column(name = "reference_code", length = 40)
    private String referenceCode;

    @Column(precision = 9, scale = 4)
    private BigDecimal multiplier;

    public Long getId() { return id; }
    public PolicyRule getRule() { return rule; }
    public void setRule(PolicyRule rule) { this.rule = rule; }
    public Integer getPosition() { return position; }
    public void setPosition(Integer position) { this.position = position; }
    public String getVariableCode() { return variableCode; }
    public void setVariableCode(String variableCode) { this.variableCode = variableCode; }
    public Integer getGroupIndex() { return groupIndex; }
    public void setGroupIndex(Integer groupIndex) { this.groupIndex = groupIndex; }
    public String getCompareVariableCode() { return compareVariableCode; }
    public void setCompareVariableCode(String compareVariableCode) { this.compareVariableCode = compareVariableCode; }
    public String getOperator() { return operator; }
    public void setOperator(String operator) { this.operator = operator; }
    public String getLiteralValue() { return literalValue; }
    public void setLiteralValue(String literalValue) { this.literalValue = literalValue; }
    public String getReferenceCode() { return referenceCode; }
    public void setReferenceCode(String referenceCode) { this.referenceCode = referenceCode; }
    public BigDecimal getMultiplier() { return multiplier; }
    public void setMultiplier(BigDecimal multiplier) { this.multiplier = multiplier; }

    public PolicyRuleCondition copy() {
        PolicyRuleCondition copy = new PolicyRuleCondition();
        copy.setVariableCode(variableCode);
        copy.setOperator(operator);
        copy.setGroupIndex(groupIndex);
        copy.setCompareVariableCode(compareVariableCode);
        copy.setLiteralValue(literalValue);
        copy.setReferenceCode(referenceCode);
        copy.setMultiplier(multiplier);
        return copy;
    }
}
