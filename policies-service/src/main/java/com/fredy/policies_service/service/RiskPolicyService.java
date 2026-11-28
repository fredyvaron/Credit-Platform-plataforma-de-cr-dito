package com.fredy.policies_service.service;

import com.fredy.policies_service.dto.ApprovalRuleDecision;
import com.fredy.policies_service.dto.ApprovalRuleLookupRequest;
import com.fredy.policies_service.dto.ApprovalRuleRequest;
import com.fredy.policies_service.dto.PolicyRequest;
import com.fredy.policies_service.entity.PolicyApprovalRule;
import com.fredy.policies_service.entity.PolicyAuditEvent;
import com.fredy.policies_service.entity.RiskPolicy;
import com.fredy.policies_service.repository.PolicyAuditRepository;
import com.fredy.policies_service.repository.RiskPolicyRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

@Service
public class RiskPolicyService {
    private static final int DEFAULT_LOW_RISK_MIN_SCORE = 80;
    private static final int DEFAULT_MEDIUM_RISK_MIN_SCORE = 60;
    private static final com.fredy.policies_service.entity.AmortizationMethod DEFAULT_AMORTIZATION_METHOD = com.fredy.policies_service.entity.AmortizationMethod.FRENCH;
    private static final BigDecimal DEFAULT_LOW_RISK_ANNUAL_RATE = new BigDecimal("12.00");
    private static final BigDecimal DEFAULT_MEDIUM_RISK_ANNUAL_RATE = new BigDecimal("18.00");
    private static final BigDecimal DEFAULT_HIGH_RISK_ANNUAL_RATE = new BigDecimal("24.00");
    private static final BigDecimal MINIMUM_MONTHLY_INCOME = new BigDecimal("1750905.00");
    private static final BigDecimal MAX_ANNUAL_RATE = new BigDecimal("100.00");
    private static final String RISK_MANAGER = "GERENTE_RIESGO";
    private static final Set<String> EDITOR_ROLES = Set.of(RISK_MANAGER);

    private final RiskPolicyRepository repository;
    private final PolicyAuditRepository auditRepository;

    public RiskPolicyService(RiskPolicyRepository repository, PolicyAuditRepository auditRepository) {
        this.repository = repository;
        this.auditRepository = auditRepository;
    }

    public RiskPolicy getCurrent() {
        return repository.findFirstByActiveTrueOrderByIdDesc()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No hay una política de riesgo vigente"));
    }

    public List<PolicyAuditEvent> auditCurrent() {
        RiskPolicy current = getCurrent();
        return auditRepository.findByPolicyIdOrderByCreatedAtAscIdAsc(current.getId());
    }

    @Transactional
    public RiskPolicy saveCurrent(PolicyRequest request, String actor, String role) {
        requireEditor(role);
        String changeReason = requireChangeReason(request.changeReason());
        RiskPolicy policy = repository.findFirstByActiveTrueOrderByIdDesc()
                .orElseGet(RiskPolicy::new);
        boolean creating = policy.getId() == null;

        applyRequest(policy, request, actor);
        requireCatchAllRule(policy);
        policy.setActive(true);
        policy.setChangeReason(changeReason);
        policy.setUpdatedAt(Instant.now());
        if (creating) {
            policy.setCreatedBy(actor);
            policy.setRevision(1);
        } else {
            int currentRevision = policy.getRevision() == null ? 1 : policy.getRevision();
            policy.setRevision(currentRevision + 1);
        }

        RiskPolicy saved = repository.saveAndFlush(policy);
        recordAudit(saved, creating ? "CREATED" : "UPDATED", actor, changeReason);
        return saved;
    }

    public ApprovalRuleDecision resolveApprovalRule(ApprovalRuleLookupRequest request) {
        RiskPolicy policy = getCurrent();
        PolicyApprovalRule selected = policy.getApprovalRules().stream()
                .filter(rule -> matches(rule, request))
                .max(Comparator.comparingInt(PolicyApprovalRule::getPriority)
                        .thenComparing(PolicyApprovalRule::getId, Comparator.reverseOrder()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "No hay una regla de aprobación aplicable para la solicitud"));
        return new ApprovalRuleDecision(
                policy.getId(),
                selected.getId(),
                selected.getRequiredRole(),
                selected.isOfficeScoped(),
                request.clientRiskLevel(),
                request.officeRiskLevel(),
                policy.getDefaultAmortizationMethod(),
                annualRateFor(policy, request.clientRiskLevel()),
                policy.getMinimumMonthlyIncome(),
                policy.getMaxPaymentToIncomeRatio(),
                policy.getMaxDebtToIncomeRatio(),
                policy.isRequireCodebtorBelowMinimumIncome());
    }

    private boolean matches(PolicyApprovalRule rule, ApprovalRuleLookupRequest request) {
        if (!rule.isActive()) {
            return false;
        }
        if (request.amount().compareTo(rule.getMinAmount()) < 0) {
            return false;
        }
        if (rule.getMaxAmount() != null && request.amount().compareTo(rule.getMaxAmount()) > 0) {
            return false;
        }
        if (rule.getOfficeCode() != null && !rule.getOfficeCode().equals(request.officeCode())) {
            return false;
        }
        if (rule.getOfficeRiskLevel() != null && rule.getOfficeRiskLevel() != request.officeRiskLevel()) {
            return false;
        }
        return rule.getClientRiskLevel() == null || rule.getClientRiskLevel() == request.clientRiskLevel();
    }

    private void applyRequest(RiskPolicy policy, PolicyRequest request, String actor) {
        int lowRiskMinScore = request.lowRiskMinScore() == null
                ? DEFAULT_LOW_RISK_MIN_SCORE
                : request.lowRiskMinScore();
        int mediumRiskMinScore = request.mediumRiskMinScore() == null
                ? DEFAULT_MEDIUM_RISK_MIN_SCORE
                : request.mediumRiskMinScore();
        validateThresholds(request.minScore(), mediumRiskMinScore, lowRiskMinScore);

        policy.setPolicyName(request.policyName());
        policy.setMinScore(request.minScore());
        policy.setMaxAmountAutoApprove(request.maxAmountAutoApprove());
        policy.setLowRiskMinScore(lowRiskMinScore);
        policy.setMediumRiskMinScore(mediumRiskMinScore);
        policy.setDefaultAmortizationMethod(request.defaultAmortizationMethod() == null
                ? DEFAULT_AMORTIZATION_METHOD
                : request.defaultAmortizationMethod());
        policy.setLowRiskAnnualRate(validateRate(
                request.lowRiskAnnualRate(), DEFAULT_LOW_RISK_ANNUAL_RATE, "lowRiskAnnualRate"));
        policy.setMediumRiskAnnualRate(validateRate(
                request.mediumRiskAnnualRate(),
                DEFAULT_MEDIUM_RISK_ANNUAL_RATE,
                "mediumRiskAnnualRate"));
        policy.setHighRiskAnnualRate(validateRate(
                request.highRiskAnnualRate(), DEFAULT_HIGH_RISK_ANNUAL_RATE, "highRiskAnnualRate"));
        policy.setMinimumMonthlyIncome(request.minimumMonthlyIncome() == null
                ? MINIMUM_MONTHLY_INCOME
                : positive(request.minimumMonthlyIncome(), "minimumMonthlyIncome"));
        policy.setMaxPaymentToIncomeRatio(request.maxPaymentToIncomeRatio() == null
                ? new BigDecimal("30.00")
                : ratio(request.maxPaymentToIncomeRatio(), "maxPaymentToIncomeRatio"));
        policy.setMaxDebtToIncomeRatio(request.maxDebtToIncomeRatio() == null
                ? new BigDecimal("40.00")
                : ratio(request.maxDebtToIncomeRatio(), "maxDebtToIncomeRatio"));
        policy.setRequireCodebtorBelowMinimumIncome(
                request.requireCodebtorBelowMinimumIncome() == null
                        || request.requireCodebtorBelowMinimumIncome());
        policy.clearApprovalRules();
        if (request.approvalRules() != null) {
            request.approvalRules().forEach(rule -> policy.addApprovalRule(toRule(rule)));
        }
        policy.setUpdatedBy(actor);
    }

    private PolicyApprovalRule toRule(ApprovalRuleRequest request) {
        PolicyApprovalRule rule = new PolicyApprovalRule();
        rule.setMinAmount(request.minAmount());
        rule.setMaxAmount(request.maxAmount());
        rule.setOfficeCode(isBlank(request.officeCode()) ? null : request.officeCode().trim());
        rule.setOfficeRiskLevel(request.officeRiskLevel());
        rule.setClientRiskLevel(request.clientRiskLevel());
        rule.setRequiredRole(request.requiredRole());
        rule.setOfficeScoped(Boolean.TRUE.equals(request.officeScoped()));
        rule.setPriority(request.priority() == null ? 0 : request.priority());
        rule.setActive(request.active() == null || request.active());
        return rule;
    }

    private void requireCatchAllRule(RiskPolicy policy) {
        boolean hasCatchAll = policy.getApprovalRules().stream()
                .anyMatch(rule -> rule.isActive()
                        && rule.getMinAmount() != null
                        && rule.getMinAmount().signum() == 0
                        && rule.getMaxAmount() == null
                        && isBlank(rule.getOfficeCode())
                        && rule.getOfficeRiskLevel() == null
                        && rule.getClientRiskLevel() == null);
        if (!hasCatchAll) {
            throw new IllegalArgumentException(
                    "La política vigente requiere una regla general desde 0 y sin límite, "
                            + "oficina ni riesgo específicos");
        }
    }

    private void requireEditor(String role) {
        if (!EDITOR_ROLES.contains(role)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "El rol no puede editar políticas");
        }
    }

    private String requireChangeReason(String changeReason) {
        if (isBlank(changeReason)) {
            throw new IllegalArgumentException("El cambio de política requiere un motivo");
        }
        return changeReason.trim();
    }

    private void recordAudit(RiskPolicy policy, String action, String actor, String reason) {
        PolicyAuditEvent event = new PolicyAuditEvent();
        event.setPolicyId(policy.getId());
        event.setVersion(policy.getRevision());
        event.setAction(action);
        event.setActor(actor);
        event.setReason(trimToNull(reason));
        event.setCreatedAt(Instant.now());
        auditRepository.save(event);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String trimToNull(String value) {
        return isBlank(value) ? null : value.trim();
    }

    private void validateThresholds(Integer minScore, int mediumRiskMinScore, int lowRiskMinScore) {
        if (lowRiskMinScore < mediumRiskMinScore) {
            throw new IllegalArgumentException(
                    "lowRiskMinScore debe ser mayor o igual a mediumRiskMinScore");
        }
        if (mediumRiskMinScore < minScore) {
            throw new IllegalArgumentException(
                    "mediumRiskMinScore debe ser mayor o igual a minScore");
        }
    }

    private BigDecimal validateRate(BigDecimal rate, BigDecimal defaultValue, String fieldName) {
        if (rate == null) {
            return defaultValue;
        }
        if (rate.signum() < 0 || rate.compareTo(MAX_ANNUAL_RATE) > 0) {
            throw new IllegalArgumentException(fieldName + " debe estar entre 0 y 100");
        }
        return rate;
    }

    private BigDecimal positive(BigDecimal value, String fieldName) {
        if (value == null || value.signum() <= 0) {
            throw new IllegalArgumentException(fieldName + " debe ser mayor que cero");
        }
        return value;
    }

    private BigDecimal ratio(BigDecimal value, String fieldName) {
        if (value == null || value.signum() <= 0 || value.compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException(fieldName + " debe estar entre 0 y 100");
        }
        return value;
    }

    private BigDecimal annualRateFor(RiskPolicy policy, com.fredy.policies_service.entity.RiskLevel riskLevel) {
        if (riskLevel == null) {
            throw new IllegalArgumentException("El nivel de riesgo del cliente es obligatorio");
        }
        return switch (riskLevel) {
            case LOW -> policy.getLowRiskAnnualRate();
            case MEDIUM -> policy.getMediumRiskAnnualRate();
            case HIGH -> policy.getHighRiskAnnualRate();
        };
    }
}
