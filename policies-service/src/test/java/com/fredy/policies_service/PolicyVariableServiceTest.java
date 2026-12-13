package com.fredy.policies_service;

import com.fredy.policies_service.dto.PolicyVariableRequest;
import com.fredy.policies_service.entity.PolicyVariable;
import com.fredy.policies_service.entity.ReferenceAuditEvent;
import com.fredy.policies_service.repository.PolicyVariableRepository;
import com.fredy.policies_service.repository.ReferenceAuditRepository;
import com.fredy.policies_service.service.PolicyVariableService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PolicyVariableServiceTest {

    private final PolicyVariableRepository repository = mock(PolicyVariableRepository.class);
    private final ReferenceAuditRepository audits = mock(ReferenceAuditRepository.class);
    private final PolicyVariableService service = new PolicyVariableService(
            repository, audits, Clock.fixed(Instant.parse("2026-12-05T12:00:00Z"), ZoneOffset.UTC));
    private final List<PolicyVariable> catalog = new ArrayList<>();

    @BeforeEach
    void setUp() {
        catalog.add(new PolicyVariable("REQUESTED_AMOUNT", "Monto", "NUMBER"));
        catalog.add(new PolicyVariable("MONTHLY_INCOME", "Ingreso", "NUMBER"));
        catalog.add(new PolicyVariable("CLIENT_TYPE", "Tipo", "TEXT"));
        PolicyVariable docs = new PolicyVariable("INCOME_PROOF_DOCUMENTS", "Soportes", "NUMBER");
        docs.setStages("APPROVAL,DISBURSEMENT");
        catalog.add(docs);
        catalog.add(derived("PAYMENT_RATIO", "REQUESTED_AMOUNT / MONTHLY_INCOME"));
        when(repository.findAll()).thenReturn(catalog);
        catalog.forEach(variable -> when(repository.findById(variable.getCode())).thenReturn(Optional.of(variable)));
        when(repository.saveAndFlush(any(PolicyVariable.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private static PolicyVariable derived(String code, String expression) {
        PolicyVariable variable = new PolicyVariable(code, code, "NUMBER");
        variable.setSourceType(PolicyVariable.DERIVED);
        variable.setExpression(expression);
        variable.setStages("ANALYSIS");
        return variable;
    }

    private static PolicyVariableRequest request(String code, String expression, List<String> stages) {
        return new PolicyVariableRequest(code, " Cuota sobre ingreso ", expression, stages, null, null, "Nueva métrica");
    }

    @Test
    void riskManagerCreatesDerivedVariableWithAudit() {
        PolicyVariable created = service.create(request("LOAN_TO_INCOME",
                "REQUESTED_AMOUNT / (MONTHLY_INCOME * 12)", List.of("APPROVAL", "ANALYSIS")), "riesgo", "GERENTE_RIESGO");

        assertEquals(PolicyVariable.DERIVED, created.getSourceType());
        assertEquals("ANALYSIS,APPROVAL", created.getStages());
        assertEquals("Cuota sobre ingreso", created.getLabel());
        assertEquals("riesgo", created.getUpdatedBy());
        ArgumentCaptor<ReferenceAuditEvent> event = ArgumentCaptor.forClass(ReferenceAuditEvent.class);
        verify(audits).save(event.capture());
        assertEquals("POLICY_VARIABLE", event.getValue().getEntityType());
        assertEquals("CREATED", event.getValue().getAction());
    }

    @Test
    void onlyRiskManagerCanWriteVariables() {
        assertThrows(ResponseStatusException.class, () -> service.create(
                request("LOAN_TO_INCOME", "REQUESTED_AMOUNT / MONTHLY_INCOME", List.of("ANALYSIS")),
                "analista", "ANALISTA_RIESGOS"));
        assertThrows(ResponseStatusException.class, () -> service.delete(
                "PAYMENT_RATIO", "Motivo", "analista", "ANALISTA_RIESGOS"));
    }

    @Test
    void rejectsInvalidFormulas() {
        for (String expression : List.of(
                "12 * 3",                              // sin variables
                "UNKNOWN / MONTHLY_INCOME",            // variable desconocida
                "PAYMENT_RATIO * 2",                   // derivada encadenada
                "CLIENT_TYPE + 1",                     // texto
                "INCOME_PROOF_DOCUMENTS + 1",          // no existe en ANALYSIS
                "REQUESTED_AMOUNT / ",                 // sintaxis
                "Runtime.exec(MONTHLY_INCOME)")) {     // no es aritmética
            assertThrows(IllegalArgumentException.class, () -> service.create(
                    request("LOAN_TO_INCOME", expression, List.of("ANALYSIS")), "riesgo", "GERENTE_RIESGO"),
                    expression);
        }
        when(repository.existsById("PAYMENT_RATIO")).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> service.create(
                request("PAYMENT_RATIO", "REQUESTED_AMOUNT / MONTHLY_INCOME", List.of("ANALYSIS")),
                "riesgo", "GERENTE_RIESGO"));
    }

    @Test
    void formulaUsedByActivePolicyCannotChangeOrBeDeleted() {
        when(repository.countActiveRuleUsages("PAYMENT_RATIO")).thenReturn(1L);

        assertThrows(IllegalStateException.class, () -> service.update("PAYMENT_RATIO",
                request("PAYMENT_RATIO", "REQUESTED_AMOUNT / MONTHLY_INCOME * 100", List.of("ANALYSIS")),
                "riesgo", "GERENTE_RIESGO"));
        assertThrows(IllegalStateException.class, () -> service.delete(
                "PAYMENT_RATIO", "Motivo", "riesgo", "GERENTE_RIESGO"));

        // Cambiar solo el nombre sí está permitido.
        PolicyVariable renamed = service.update("PAYMENT_RATIO",
                request("PAYMENT_RATIO", "REQUESTED_AMOUNT / MONTHLY_INCOME", List.of("ANALYSIS")),
                "riesgo", "GERENTE_RIESGO");
        assertEquals("Cuota sobre ingreso", renamed.getLabel());
    }

    @Test
    void sourceVariablesOnlyChangeLabelDescriptionAndStatus() {
        assertThrows(IllegalArgumentException.class, () -> service.update("MONTHLY_INCOME",
                request("MONTHLY_INCOME", "REQUESTED_AMOUNT * 2", List.of("ANALYSIS", "APPROVAL", "DISBURSEMENT")),
                "riesgo", "GERENTE_RIESGO"));
        assertThrows(IllegalArgumentException.class, () -> service.update("MONTHLY_INCOME",
                request("MONTHLY_INCOME", null, List.of("ANALYSIS")), "riesgo", "GERENTE_RIESGO"));
        assertThrows(IllegalArgumentException.class, () -> service.delete(
                "MONTHLY_INCOME", "Motivo", "riesgo", "GERENTE_RIESGO"));
        // No se desactiva una variable que usa la fórmula de una derivada activa.
        assertThrows(IllegalStateException.class, () -> service.update("MONTHLY_INCOME",
                new PolicyVariableRequest("MONTHLY_INCOME", "Ingreso", null,
                        List.of("ANALYSIS", "APPROVAL", "DISBURSEMENT"), null, "INACTIVE", "Ya no se usa"),
                "riesgo", "GERENTE_RIESGO"));

        PolicyVariable renamed = service.update("MONTHLY_INCOME", request("MONTHLY_INCOME", null,
                List.of("ANALYSIS", "APPROVAL", "DISBURSEMENT")), "riesgo", "GERENTE_RIESGO");
        assertEquals("Cuota sobre ingreso", renamed.getLabel());
    }

    @Test
    void unusedDerivedVariableIsDeletedAndHistoricallyUsedOneIsDeactivated() {
        assertNull(service.delete("PAYMENT_RATIO", "Sin uso", "riesgo", "GERENTE_RIESGO"));
        verify(repository).delete(catalog.get(4));

        PolicyVariable used = derived("OLD_RATIO", "REQUESTED_AMOUNT / MONTHLY_INCOME");
        when(repository.findById("OLD_RATIO")).thenReturn(Optional.of(used));
        when(repository.countRuleUsages("OLD_RATIO")).thenReturn(3L);

        PolicyVariable deactivated = service.delete("OLD_RATIO", "Reemplazada", "riesgo", "GERENTE_RIESGO");

        assertEquals("INACTIVE", deactivated.getStatus());
        verify(repository, never()).delete(used);
    }
}
