package com.fredy.policies_service.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "risk_policies")
public class RiskPolicy {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String policyName;
    private Integer minScore;
    @Column(precision = 19, scale = 2)
    private BigDecimal maxAmountAutoApprove;
    private boolean active;
    @Column(name = "low_risk_min_score", nullable = false)
    private Integer lowRiskMinScore = 80;
    @Column(name = "medium_risk_min_score", nullable = false)
    private Integer mediumRiskMinScore = 60;
    @Enumerated(EnumType.STRING)
    @Column(name = "default_amortization_method", nullable = false, length = 20)
    private AmortizationMethod defaultAmortizationMethod = AmortizationMethod.FRENCH;
    @Column(name = "low_risk_annual_rate", nullable = false, precision = 7, scale = 4)
    private BigDecimal lowRiskAnnualRate = new BigDecimal("12.0000");
    @Column(name = "medium_risk_annual_rate", nullable = false, precision = 7, scale = 4)
    private BigDecimal mediumRiskAnnualRate = new BigDecimal("18.0000");
    @Column(name = "high_risk_annual_rate", nullable = false, precision = 7, scale = 4)
    private BigDecimal highRiskAnnualRate = new BigDecimal("24.0000");
    @Column(nullable = false)
    private Integer revision = 1;
    @Column(name = "created_by", length = 100)
    private String createdBy;
    @Column(name = "updated_by", length = 100)
    private String updatedBy;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
    @Column(name = "change_reason", length = 1000)
    private String changeReason;
    @Column(name = "minimum_monthly_income", nullable = false, precision = 19, scale = 2)
    private BigDecimal minimumMonthlyIncome = new BigDecimal("1750905.00");
    @Column(name = "max_payment_to_income_ratio", nullable = false, precision = 5, scale = 2)
    private BigDecimal maxPaymentToIncomeRatio = new BigDecimal("30.00");
    @Column(name = "max_debt_to_income_ratio", nullable = false, precision = 5, scale = 2)
    private BigDecimal maxDebtToIncomeRatio = new BigDecimal("40.00");
    @Column(name = "require_codebtor_below_minimum_income", nullable = false)
    private boolean requireCodebtorBelowMinimumIncome = true;
    @OneToMany(mappedBy = "policy", cascade = CascadeType.ALL, orphanRemoval = true,
            fetch = FetchType.EAGER)
    private List<PolicyApprovalRule> approvalRules = new ArrayList<>();
    @OneToMany(mappedBy = "policy", cascade = CascadeType.ALL, orphanRemoval = true,
            fetch = FetchType.EAGER)
    @OrderBy("position ASC")
    private Set<PolicyRule> rules = new LinkedHashSet<>();
    @Column(nullable = false, length = 30)
    private String status = "ACTIVE";
    @Column(name = "parent_policy_id")
    private Long parentPolicyId;
    @Column(name = "retired_at")
    private Instant retiredAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getPolicyName() { return policyName; }
    public void setPolicyName(String policyName) { this.policyName = policyName; }
    public Integer getMinScore() { return minScore; }
    public void setMinScore(Integer minScore) { this.minScore = minScore; }
    public BigDecimal getMaxAmountAutoApprove() { return maxAmountAutoApprove; }
    public void setMaxAmountAutoApprove(BigDecimal maxAmountAutoApprove) { this.maxAmountAutoApprove = maxAmountAutoApprove; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Integer getLowRiskMinScore() { return lowRiskMinScore; }
    public void setLowRiskMinScore(Integer lowRiskMinScore) { this.lowRiskMinScore = lowRiskMinScore; }
    public Integer getMediumRiskMinScore() { return mediumRiskMinScore; }
    public void setMediumRiskMinScore(Integer mediumRiskMinScore) { this.mediumRiskMinScore = mediumRiskMinScore; }
    public AmortizationMethod getDefaultAmortizationMethod() { return defaultAmortizationMethod; }
    public void setDefaultAmortizationMethod(AmortizationMethod defaultAmortizationMethod) {
        this.defaultAmortizationMethod = defaultAmortizationMethod;
    }
    public BigDecimal getLowRiskAnnualRate() { return lowRiskAnnualRate; }
    public void setLowRiskAnnualRate(BigDecimal lowRiskAnnualRate) {
        this.lowRiskAnnualRate = lowRiskAnnualRate;
    }
    public BigDecimal getMediumRiskAnnualRate() { return mediumRiskAnnualRate; }
    public void setMediumRiskAnnualRate(BigDecimal mediumRiskAnnualRate) {
        this.mediumRiskAnnualRate = mediumRiskAnnualRate;
    }
    public BigDecimal getHighRiskAnnualRate() { return highRiskAnnualRate; }
    public void setHighRiskAnnualRate(BigDecimal highRiskAnnualRate) {
        this.highRiskAnnualRate = highRiskAnnualRate;
    }
    public Integer getRevision() { return revision; }
    public void setRevision(Integer revision) { this.revision = revision; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public BigDecimal getMinimumMonthlyIncome() { return minimumMonthlyIncome; }
    public void setMinimumMonthlyIncome(BigDecimal minimumMonthlyIncome) {
        this.minimumMonthlyIncome = minimumMonthlyIncome;
    }
    public BigDecimal getMaxPaymentToIncomeRatio() { return maxPaymentToIncomeRatio; }
    public void setMaxPaymentToIncomeRatio(BigDecimal maxPaymentToIncomeRatio) {
        this.maxPaymentToIncomeRatio = maxPaymentToIncomeRatio;
    }
    public BigDecimal getMaxDebtToIncomeRatio() { return maxDebtToIncomeRatio; }
    public void setMaxDebtToIncomeRatio(BigDecimal maxDebtToIncomeRatio) {
        this.maxDebtToIncomeRatio = maxDebtToIncomeRatio;
    }
    public boolean isRequireCodebtorBelowMinimumIncome() {
        return requireCodebtorBelowMinimumIncome;
    }
    public void setRequireCodebtorBelowMinimumIncome(boolean requireCodebtorBelowMinimumIncome) {
        this.requireCodebtorBelowMinimumIncome = requireCodebtorBelowMinimumIncome;
    }
    public List<PolicyApprovalRule> getApprovalRules() { return approvalRules; }
    public void setApprovalRules(List<PolicyApprovalRule> approvalRules) { this.approvalRules = approvalRules; }
    public void addApprovalRule(PolicyApprovalRule rule) {
        rule.setPolicy(this);
        approvalRules.add(rule);
    }
    public void clearApprovalRules() {
        approvalRules.clear();
    }
    public Set<PolicyRule> getRules() { return rules; }
    public void addRule(PolicyRule rule) {
        rule.setPolicy(this);
        rule.setPosition(rules.size());
        rules.add(rule);
    }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getParentPolicyId() { return parentPolicyId; }
    public void setParentPolicyId(Long parentPolicyId) { this.parentPolicyId = parentPolicyId; }
    public Instant getRetiredAt() { return retiredAt; }
    public void setRetiredAt(Instant retiredAt) { this.retiredAt = retiredAt; }
}
