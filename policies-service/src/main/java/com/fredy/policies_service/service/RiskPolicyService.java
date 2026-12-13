package com.fredy.policies_service.service;

import com.fredy.policies_service.dto.ActivePolicyRulesResponse;
import com.fredy.policies_service.dto.ApprovalRuleDecision;
import com.fredy.policies_service.dto.ApprovalRuleLookupRequest;
import com.fredy.policies_service.dto.ApprovalRuleRequest;
import com.fredy.policies_service.dto.PolicyRequest;
import com.fredy.policies_service.entity.PolicyApprovalRule;
import com.fredy.policies_service.entity.PolicyAuditEvent;
import com.fredy.policies_service.entity.PolicyRuleCondition;
import com.fredy.policies_service.entity.PolicyVariable;
import com.fredy.policies_service.entity.RiskPolicy;
import com.fredy.policies_service.repository.PolicyAuditRepository;
import com.fredy.policies_service.repository.PolicyVariableRepository;
import com.fredy.policies_service.repository.RiskPolicyRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class RiskPolicyService {
    private static final int DEFAULT_LOW_RISK_MIN_SCORE = 80;
    private static final int DEFAULT_MEDIUM_RISK_MIN_SCORE = 60;
    private static final com.fredy.policies_service.entity.AmortizationMethod DEFAULT_AMORTIZATION_METHOD = com.fredy.policies_service.entity.AmortizationMethod.FRENCH;
    private static final BigDecimal DEFAULT_LOW_RISK_ANNUAL_RATE = new BigDecimal("12.00");
    private static final BigDecimal DEFAULT_MEDIUM_RISK_ANNUAL_RATE = new BigDecimal("18.00");
    private static final BigDecimal DEFAULT_HIGH_RISK_ANNUAL_RATE = new BigDecimal("24.00");
    private static final BigDecimal MAX_ANNUAL_RATE = new BigDecimal("100.00");
    private static final String RISK_MANAGER = "GERENTE_RIESGO";
    private static final Set<String> EDITOR_ROLES = Set.of(RISK_MANAGER);

    private final RiskPolicyRepository repository;
    private final PolicyAuditRepository auditRepository;
    private final MinimumWageService minimumWageService;
    private final PolicyRuleFactory ruleFactory;
    private final PolicyVariableRepository variableRepository;
    private final RiskGroupService riskGroupService;

    public RiskPolicyService(
            RiskPolicyRepository repository,
            PolicyAuditRepository auditRepository,
            MinimumWageService minimumWageService,
            PolicyRuleFactory ruleFactory,
            PolicyVariableRepository variableRepository,
            RiskGroupService riskGroupService) {
        this.repository = repository;
        this.auditRepository = auditRepository;
        this.minimumWageService = minimumWageService;
        this.ruleFactory = ruleFactory;
        this.variableRepository = variableRepository;
        this.riskGroupService = riskGroupService;
    }

    public RiskPolicy getCurrent() {
        return repository.findFirstByActiveTrueOrderByIdDesc()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No hay una política de riesgo vigente"));
    }

    /** Historial completo: cada versión es un registro propio, así que se listan todas. */
    public List<PolicyAuditEvent> auditCurrent() {
        getCurrent();
        return auditRepository.findAllByOrderByCreatedAtAscIdAsc();
    }

    public List<PolicyVariable> variables() {
        return variableRepository.findAllByOrderByCodeAsc();
    }

    /**
     * Cada guardado crea una versión nueva e inmutable: la vigente pasa a RETIRED y la nueva
     * apunta a ella con parent_policy_id. Así una evaluación puede citar la versión exacta.
     */
    @Transactional
    public RiskPolicy saveCurrent(PolicyRequest request, String actor, String role) {
        requireEditor(role);
        String changeReason = requireChangeReason(request.changeReason());
        RiskPolicy current = repository.findFirstByActiveTrueOrderByIdDesc().orElse(null);

        RiskPolicy policy = new RiskPolicy();
        applyRequest(policy, request, actor);
        requireCatchAllRule(policy);
        if (request.rules() != null) {
            ruleFactory.build(request.rules()).forEach(policy::addRule);
        } else if (current != null) {
            current.getRules().forEach(rule -> policy.addRule(rule.copy()));
        } else {
            ruleFactory.build(DefaultPolicyRules.RULES).forEach(policy::addRule);
        }

        Instant now = Instant.now();
        if (current != null) {
            current.setActive(false);
            current.setStatus("RETIRED");
            current.setRetiredAt(now);
            repository.saveAndFlush(current);
            policy.setParentPolicyId(current.getId());
            policy.setRevision((current.getRevision() == null ? 1 : current.getRevision()) + 1);
        } else {
            policy.setRevision(1);
        }
        policy.setActive(true);
        policy.setStatus("ACTIVE");
        policy.setCreatedBy(actor);
        policy.setChangeReason(changeReason);
        policy.setUpdatedAt(now);

        RiskPolicy saved = repository.saveAndFlush(policy);
        recordAudit(saved, current == null ? "CREATED" : "UPDATED", actor, changeReason);
        return saved;
    }

    /** Reglas de la versión activa con los umbrales resueltos, para que risks-service las aplique y copie. */
    public ActivePolicyRulesResponse activeRules() {
        RiskPolicy policy = getCurrent();
        Map<String, PolicyVariable> catalog = variableRepository.findAll().stream()
                .collect(Collectors.toMap(PolicyVariable::getCode, Function.identity()));
        boolean needsWage = policy.getRules().stream()
                .flatMap(rule -> rule.getConditions().stream())
                .anyMatch(condition -> condition.getReferenceCode() != null);
        Integer wageYear = needsWage ? minimumWageService.currentYear() : null;
        BigDecimal wage = needsWage ? minimumWageService.currentBaseSalary() : null;

        List<ActivePolicyRulesResponse.Rule> rules = policy.getRules().stream()
                .map(rule -> new ActivePolicyRulesResponse.Rule(
                        rule.getCode(),
                        rule.getName(),
                        rule.getMessage(),
                        rule.getAction(),
                        rule.getConditions().stream()
                                .map(condition -> resolve(condition, catalog, wageYear, wage))
                                .toList(),
                        rule.getStage(),
                        rule.getRequiredRole()))
                .toList();
        // Fórmulas de las variables derivadas que usan las reglas, directamente o como comparación.
        List<ActivePolicyRulesResponse.DerivedVariable> derived = policy.getRules().stream()
                .flatMap(rule -> rule.getConditions().stream())
                .flatMap(condition -> java.util.stream.Stream.of(
                        condition.getVariableCode(), condition.getCompareVariableCode()))
                .filter(java.util.Objects::nonNull)
                .distinct()
                .map(catalog::get)
                .filter(variable -> variable != null && PolicyVariable.DERIVED.equals(variable.getSourceType()))
                .map(variable -> new ActivePolicyRulesResponse.DerivedVariable(
                        variable.getCode(), variable.getLabel(), variable.getExpression()))
                .toList();
        List<ActivePolicyRulesResponse.RiskGroupBand> groups = riskGroupService.findAll().stream()
                .filter(group -> "ACTIVE".equals(group.getStatus()))
                .map(group -> new ActivePolicyRulesResponse.RiskGroupBand(
                        group.getCode(), group.getName(), group.getMinScore(), group.getMaxScore(),
                        group.getRiskLevel(), group.getDecision()))
                .toList();
        return new ActivePolicyRulesResponse(policy.getId(), policy.getRevision(), groups, rules, derived);
    }

    private ActivePolicyRulesResponse.Condition resolve(
            PolicyRuleCondition condition,
            Map<String, PolicyVariable> catalog,
            Integer wageYear,
            BigDecimal wage) {
        PolicyVariable variable = catalog.get(condition.getVariableCode());
        if (condition.getCompareVariableCode() != null) {
            PolicyVariable other = catalog.get(condition.getCompareVariableCode());
            return new ActivePolicyRulesResponse.Condition(
                    variable.getCode(), variable.getLabel(), variable.getDataType(), condition.getOperator(),
                    null, null, null, null, condition.getMultiplier(), condition.getGroupIndex(),
                    other.getCode(), other.getLabel());
        }
        if (condition.getReferenceCode() == null) {
            return new ActivePolicyRulesResponse.Condition(
                    variable.getCode(), variable.getLabel(), variable.getDataType(), condition.getOperator(),
                    condition.getLiteralValue(), null, null, null, null, condition.getGroupIndex(), null, null);
        }
        BigDecimal threshold = wage.multiply(condition.getMultiplier()).setScale(2, RoundingMode.HALF_UP);
        return new ActivePolicyRulesResponse.Condition(
                variable.getCode(), variable.getLabel(), variable.getDataType(), condition.getOperator(),
                threshold.toPlainString(), condition.getReferenceCode(), wageYear, wage, condition.getMultiplier(),
                condition.getGroupIndex(), null, null);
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
                ? minimumWageService.currentBaseSalary()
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
