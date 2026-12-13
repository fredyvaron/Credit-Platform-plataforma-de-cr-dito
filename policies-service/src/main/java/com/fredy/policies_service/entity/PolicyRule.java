package com.fredy.policies_service.entity;

import jakarta.persistence.*;

import java.util.LinkedHashSet;
import java.util.Set;

/** Regla de exclusión: se dispara cuando se cumplen TODAS sus condiciones (unidas por "Y"). */
@Entity
@Table(name = "policy_rules")
public class PolicyRule {
    public static final String RETURN_FOR_CORRECTION = "RETURN_FOR_CORRECTION";
    public static final String MANUAL_REVIEW = "MANUAL_REVIEW";
    public static final String BLOCK = "BLOCK";
    public static final String REQUIRE_ROLE = "REQUIRE_ROLE";
    public static final String ANALYSIS = "ANALYSIS";
    public static final String APPROVAL = "APPROVAL";
    public static final String DISBURSEMENT = "DISBURSEMENT";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "policy_id", nullable = false)
    private RiskPolicy policy;

    @Column(nullable = false)
    private Integer position;

    @Column(nullable = false, length = 40)
    private String code;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false, length = 500)
    private String message;

    @Column(nullable = false, length = 30)
    private String action = RETURN_FOR_CORRECTION;
    @Column(nullable = false, length = 20)
    private String stage = ANALYSIS;
    @Column(name = "required_role", length = 40)
    private String requiredRole;

    @OneToMany(mappedBy = "rule", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("position ASC")
    private Set<PolicyRuleCondition> conditions = new LinkedHashSet<>();

    public Long getId() { return id; }
    public RiskPolicy getPolicy() { return policy; }
    public void setPolicy(RiskPolicy policy) { this.policy = policy; }
    public Integer getPosition() { return position; }
    public void setPosition(Integer position) { this.position = position; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getStage() { return stage; }
    public void setStage(String stage) { this.stage = stage; }
    public String getRequiredRole() { return requiredRole; }
    public void setRequiredRole(String requiredRole) { this.requiredRole = requiredRole; }
    public Set<PolicyRuleCondition> getConditions() { return conditions; }

    public void addCondition(PolicyRuleCondition condition) {
        condition.setRule(this);
        condition.setPosition(conditions.size());
        conditions.add(condition);
    }

    public PolicyRule copy() {
        PolicyRule copy = new PolicyRule();
        copy.setCode(code);
        copy.setName(name);
        copy.setMessage(message);
        copy.setAction(action);
        copy.setStage(stage);
        copy.setRequiredRole(requiredRole);
        conditions.forEach(condition -> copy.addCondition(condition.copy()));
        return copy;
    }
}
