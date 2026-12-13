package com.fredy.policies_service;

import com.fredy.policies_service.dto.ApprovalRuleDecision;
import com.fredy.policies_service.dto.ApprovalRuleLookupRequest;
import com.fredy.policies_service.entity.AmortizationMethod;
import com.fredy.policies_service.entity.PolicyApprovalRule;
import com.fredy.policies_service.entity.RiskLevel;
import com.fredy.policies_service.entity.RiskPolicy;
import com.fredy.policies_service.repository.PolicyAuditRepository;
import com.fredy.policies_service.repository.RiskPolicyRepository;
import com.fredy.policies_service.service.RiskPolicyService;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PolicyApprovalRuleServiceTest {

    private final RiskPolicyRepository repository = mock(RiskPolicyRepository.class);
    private final PolicyAuditRepository auditRepository = mock(PolicyAuditRepository.class);
    private final com.fredy.policies_service.repository.PolicyVariableRepository variableRepository =
            mock(com.fredy.policies_service.repository.PolicyVariableRepository.class);
    private final com.fredy.policies_service.service.MinimumWageService minimumWageService =
            mock(com.fredy.policies_service.service.MinimumWageService.class);
    private final RiskPolicyService service =
            new RiskPolicyService(repository, auditRepository, minimumWageService,
                    new com.fredy.policies_service.service.PolicyRuleFactory(variableRepository), variableRepository,
                    mock(com.fredy.policies_service.service.RiskGroupService.class));

    @Test
    void selectsMostSpecificRuleByPriority() {
        RiskPolicy policy = policy();
        policy.addApprovalRule(rule(1L, "0", "5000", null, null, null,
                "GERENTE_SUCURSAL", true, 1));
        policy.addApprovalRule(rule(2L, "0", "5000", "CENTRAL", RiskLevel.MEDIUM, RiskLevel.HIGH,
                "GERENTE_RIESGO", false, 20));
        when(repository.findFirstByActiveTrueOrderByIdDesc()).thenReturn(Optional.of(policy));

        ApprovalRuleDecision decision = service.resolveApprovalRule(
                new ApprovalRuleLookupRequest(new BigDecimal("1500"), "CENTRAL",
                        RiskLevel.MEDIUM, RiskLevel.HIGH));

        assertEquals(2L, decision.ruleId());
        assertEquals("GERENTE_RIESGO", decision.requiredRole());
        assertEquals(RiskLevel.HIGH, decision.clientRiskLevel());
        assertEquals(0, new BigDecimal("24.0000").compareTo(decision.annualInterestRate()));
    }

    @Test
    void resolvesRateFromClientRiskAndPolicyMethod() {
        RiskPolicy policy = policy();
        policy.setDefaultAmortizationMethod(AmortizationMethod.GERMAN);
        policy.setLowRiskAnnualRate(new BigDecimal("11.5000"));
        policy.setMediumRiskAnnualRate(new BigDecimal("17.5000"));
        policy.setHighRiskAnnualRate(new BigDecimal("23.5000"));
        policy.addApprovalRule(rule(1L, "0", null, null, null, null,
                "GERENTE_RIESGO", false, 0));
        when(repository.findFirstByActiveTrueOrderByIdDesc()).thenReturn(Optional.of(policy));

        ApprovalRuleDecision decision = service.resolveApprovalRule(
                new ApprovalRuleLookupRequest(new BigDecimal("1500"), "CENTRAL",
                        RiskLevel.MEDIUM, RiskLevel.MEDIUM));

        assertEquals(AmortizationMethod.GERMAN, decision.amortizationMethod());
        assertEquals(0, new BigDecimal("17.5000").compareTo(decision.annualInterestRate()));
    }

    @Test
    void breaksPriorityTieByLowestId() {
        RiskPolicy policy = policy();
        policy.addApprovalRule(rule(5L, "0", "5000", null, null, null,
                "GERENTE_SUCURSAL", false, 10));
        policy.addApprovalRule(rule(3L, "0", "5000", null, null, null,
                "ANALISTA_RIESGOS", false, 10));
        when(repository.findFirstByActiveTrueOrderByIdDesc()).thenReturn(Optional.of(policy));

        ApprovalRuleDecision decision = service.resolveApprovalRule(
                new ApprovalRuleLookupRequest(new BigDecimal("1500"), "CENTRAL",
                        RiskLevel.MEDIUM, RiskLevel.HIGH));

        assertEquals(3L, decision.ruleId());
        assertEquals("ANALISTA_RIESGOS", decision.requiredRole());
    }

    @Test
    void rejectsWhenNoRuleMatches() {
        RiskPolicy policy = policy();
        policy.addApprovalRule(rule(1L, "0", "500", "NORTH", RiskLevel.LOW, null,
                "GERENTE_SUCURSAL", true, 1));
        when(repository.findFirstByActiveTrueOrderByIdDesc()).thenReturn(Optional.of(policy));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.resolveApprovalRule(new ApprovalRuleLookupRequest(
                        new BigDecimal("1500"), "CENTRAL", RiskLevel.MEDIUM, RiskLevel.LOW)));

        assertEquals(409, exception.getStatusCode().value());
    }

    private RiskPolicy policy() {
        RiskPolicy policy = new RiskPolicy();
        policy.setId(1L);
        policy.setPolicyName("Politica");
        policy.setMinScore(60);
        policy.setMaxAmountAutoApprove(new BigDecimal("5000"));
        policy.setActive(true);
        return policy;
    }

    private PolicyApprovalRule rule(
            Long id,
            String min,
            String max,
            String officeCode,
            RiskLevel officeRisk,
            RiskLevel clientRisk,
            String role,
            boolean officeScoped,
            int priority) {
        PolicyApprovalRule rule = new PolicyApprovalRule();
        rule.setId(id);
        rule.setMinAmount(new BigDecimal(min));
        rule.setMaxAmount(max == null ? null : new BigDecimal(max));
        rule.setOfficeCode(officeCode);
        rule.setOfficeRiskLevel(officeRisk);
        rule.setClientRiskLevel(clientRisk);
        rule.setRequiredRole(role);
        rule.setOfficeScoped(officeScoped);
        rule.setPriority(priority);
        rule.setActive(true);
        return rule;
    }
}
