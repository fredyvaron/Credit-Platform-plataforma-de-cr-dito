package com.fredy.policies_service.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "policy_approval_rules")
public class PolicyApprovalRule {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "policy_id", nullable = false)
    private RiskPolicy policy;

    @Column(name = "min_amount", precision = 19, scale = 2, nullable = false)
    private BigDecimal minAmount;

    @Column(name = "max_amount", precision = 19, scale = 2)
    private BigDecimal maxAmount;

    @Column(name = "office_code", length = 50)
    private String officeCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "office_risk_level", length = 20)
    private RiskLevel officeRiskLevel;

    @Enumerated(EnumType.STRING)
    @Column(name = "client_risk_level", length = 20)
    private RiskLevel clientRiskLevel;

    @Column(name = "required_role", nullable = false, length = 50)
    private String requiredRole;

    @Column(name = "office_scoped", nullable = false)
    private boolean officeScoped;

    @Column(nullable = false)
    private int priority;

    @Column(nullable = false)
    private boolean active;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public RiskPolicy getPolicy() { return policy; }
    public void setPolicy(RiskPolicy policy) { this.policy = policy; }
    public BigDecimal getMinAmount() { return minAmount; }
    public void setMinAmount(BigDecimal minAmount) { this.minAmount = minAmount; }
    public BigDecimal getMaxAmount() { return maxAmount; }
    public void setMaxAmount(BigDecimal maxAmount) { this.maxAmount = maxAmount; }
    public String getOfficeCode() { return officeCode; }
    public void setOfficeCode(String officeCode) { this.officeCode = officeCode; }
    public RiskLevel getOfficeRiskLevel() { return officeRiskLevel; }
    public void setOfficeRiskLevel(RiskLevel officeRiskLevel) { this.officeRiskLevel = officeRiskLevel; }
    public RiskLevel getClientRiskLevel() { return clientRiskLevel; }
    public void setClientRiskLevel(RiskLevel clientRiskLevel) { this.clientRiskLevel = clientRiskLevel; }
    public String getRequiredRole() { return requiredRole; }
    public void setRequiredRole(String requiredRole) { this.requiredRole = requiredRole; }
    public boolean isOfficeScoped() { return officeScoped; }
    public void setOfficeScoped(boolean officeScoped) { this.officeScoped = officeScoped; }
    public int getPriority() { return priority; }
    public void setPriority(int priority) { this.priority = priority; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
