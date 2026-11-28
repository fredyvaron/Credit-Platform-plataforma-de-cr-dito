package com.fredy.policies_service;

import com.fredy.policies_service.dto.ApprovalRuleRequest;
import com.fredy.policies_service.dto.PolicyRequest;
import com.fredy.policies_service.entity.PolicyApprovalRule;
import com.fredy.policies_service.entity.PolicyAuditEvent;
import com.fredy.policies_service.entity.RiskPolicy;
import com.fredy.policies_service.repository.PolicyAuditRepository;
import com.fredy.policies_service.repository.RiskPolicyRepository;
import com.fredy.policies_service.service.RiskPolicyService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PolicyCurrentServiceTest {

    private final RiskPolicyRepository repository = mock(RiskPolicyRepository.class);
    private final PolicyAuditRepository auditRepository = mock(PolicyAuditRepository.class);
    private final RiskPolicyService service =
            new RiskPolicyService(repository, auditRepository);

    @Test
    void creatingCurrentPolicyRequiresCatchAllRule() {
        when(repository.findFirstByActiveTrueOrderByIdDesc()).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> service.saveCurrent(
                        request("Sin regla general", List.of(specificRule())),
                        "gerente",
                        "GERENTE_RIESGO"));

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void createsFirstCurrentPolicyWithRevisionOne() {
        when(repository.findFirstByActiveTrueOrderByIdDesc()).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any(RiskPolicy.class)))
                .thenAnswer(invocation -> {
                    RiskPolicy saved = invocation.getArgument(0);
                    saved.setId(1L);
                    return saved;
                });

        RiskPolicy saved = service.saveCurrent(
                request("Política inicial", List.of(catchAllRule(), specificRule()), "Carga inicial"),
                "gerente",
                "GERENTE_RIESGO");

        assertEquals(1L, saved.getId());
        assertTrue(saved.isActive());
        assertEquals(1, saved.getRevision());
        assertEquals("gerente", saved.getCreatedBy());
        assertEquals("gerente", saved.getUpdatedBy());
        assertEquals("Política inicial", saved.getPolicyName());
        assertEquals("Carga inicial", saved.getChangeReason());
        assertEquals(2, saved.getApprovalRules().size());
        assertNotNull(saved.getUpdatedAt());

        ArgumentCaptor<PolicyAuditEvent> audit = ArgumentCaptor.forClass(PolicyAuditEvent.class);
        verify(auditRepository).save(audit.capture());
        assertEquals("CREATED", audit.getValue().getAction());
        assertEquals(1, audit.getValue().getVersion());
        assertEquals("Carga inicial", audit.getValue().getReason());
    }

    @Test
    void updatesCurrentPolicyInPlaceAndIncrementsRevision() {
        RiskPolicy current = policy("Vigente", 3, catchAllRule());
        when(repository.findFirstByActiveTrueOrderByIdDesc()).thenReturn(Optional.of(current));
        when(repository.saveAndFlush(current)).thenReturn(current);

        RiskPolicy updated = service.saveCurrent(
                request("Vigente ajustada", List.of(catchAllRule())),
                "gerente",
                "GERENTE_RIESGO");

        assertEquals(1L, updated.getId());
        assertEquals(4, updated.getRevision());
        assertEquals("Vigente ajustada", updated.getPolicyName());
        assertEquals("gerente", updated.getUpdatedBy());
        assertEquals("gerente", updated.getCreatedBy());
        assertEquals("Ajuste de umbrales", updated.getChangeReason());

        ArgumentCaptor<PolicyAuditEvent> audit = ArgumentCaptor.forClass(PolicyAuditEvent.class);
        verify(auditRepository).save(audit.capture());
        assertEquals("UPDATED", audit.getValue().getAction());
        assertEquals(4, audit.getValue().getVersion());
        assertEquals("Ajuste de umbrales", audit.getValue().getReason());
    }

    @Test
    void requiresChangeReason() {
        when(repository.findFirstByActiveTrueOrderByIdDesc()).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> service.saveCurrent(
                        request("Política", List.of(catchAllRule()), " "),
                        "gerente",
                        "GERENTE_RIESGO"));

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void onlyRiskManagerCanSaveCurrentPolicy() {
        assertThrows(ResponseStatusException.class,
                () -> service.saveCurrent(
                        request("Política", List.of(catchAllRule())),
                        "analista",
                        "ANALISTA_RIESGOS"));

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void getCurrentFailsWhenNoPolicyIsActive() {
        when(repository.findFirstByActiveTrueOrderByIdDesc()).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, service::getCurrent);

        assertEquals(404, exception.getStatusCode().value());
    }

    @Test
    void auditCurrentUsesCurrentPolicyId() {
        RiskPolicy current = policy("Vigente", 1, catchAllRule());
        when(repository.findFirstByActiveTrueOrderByIdDesc()).thenReturn(Optional.of(current));
        when(auditRepository.findByPolicyIdOrderByCreatedAtAscIdAsc(1L)).thenReturn(List.of());

        assertTrue(service.auditCurrent().isEmpty());
        verify(auditRepository).findByPolicyIdOrderByCreatedAtAscIdAsc(1L);
    }

    private PolicyRequest request(String name, List<ApprovalRuleRequest> rules) {
        return request(name, rules, "Ajuste de umbrales");
    }

    private PolicyRequest request(String name, List<ApprovalRuleRequest> rules, String reason) {
        return new PolicyRequest(
                name,
                60,
                new BigDecimal("5000000"),
                80,
                60,
                rules,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                reason);
    }

    private RiskPolicy policy(String name, int revision, ApprovalRuleRequest ruleRequest) {
        RiskPolicy policy = new RiskPolicy();
        policy.setId(1L);
        policy.setPolicyName(name);
        policy.setMinScore(60);
        policy.setMaxAmountAutoApprove(new BigDecimal("5000000"));
        policy.setActive(true);
        policy.setRevision(revision);
        policy.setCreatedBy("gerente");
        PolicyApprovalRule rule = new PolicyApprovalRule();
        rule.setMinAmount(ruleRequest.minAmount());
        rule.setMaxAmount(ruleRequest.maxAmount());
        rule.setOfficeCode(ruleRequest.officeCode());
        rule.setOfficeRiskLevel(ruleRequest.officeRiskLevel());
        rule.setClientRiskLevel(ruleRequest.clientRiskLevel());
        rule.setRequiredRole(ruleRequest.requiredRole());
        rule.setOfficeScoped(Boolean.TRUE.equals(ruleRequest.officeScoped()));
        rule.setPriority(ruleRequest.priority());
        rule.setActive(Boolean.TRUE.equals(ruleRequest.active()));
        policy.addApprovalRule(rule);
        return policy;
    }

    private ApprovalRuleRequest catchAllRule() {
        return new ApprovalRuleRequest(
                BigDecimal.ZERO,
                null,
                null,
                null,
                null,
                "GERENTE_RIESGO",
                false,
                0,
                true);
    }

    private ApprovalRuleRequest specificRule() {
        return new ApprovalRuleRequest(
                BigDecimal.ZERO,
                new BigDecimal("5000"),
                "CENTRAL",
                null,
                null,
                "ANALISTA_RIESGOS",
                false,
                10,
                true);
    }
}
