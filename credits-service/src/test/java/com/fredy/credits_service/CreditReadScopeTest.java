package com.fredy.credits_service;

import com.fredy.credits_service.client.ClientDirectoryClient;
import com.fredy.credits_service.client.OfficeDirectoryClient;
import com.fredy.credits_service.client.PolicyRuleClient;
import com.fredy.credits_service.client.RiskServiceClient;
import com.fredy.credits_service.entity.CreditRequest;
import com.fredy.credits_service.repository.CreditRequestRepository;
import com.fredy.credits_service.service.BankAccountEncryptionService;
import com.fredy.credits_service.service.CreditRequestService;
import com.fredy.credits_service.service.InstallmentPlanCalculator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CreditReadScopeTest {
    private CreditRequestRepository repository;
    private CreditRequestService service;
    private final CreditRequest centralCredit = new CreditRequest();

    @BeforeEach
    void setUp() {
        repository = mock(CreditRequestRepository.class);
        service = new CreditRequestService(
                repository,
                mock(ClientDirectoryClient.class),
                mock(OfficeDirectoryClient.class),
                mock(RiskServiceClient.class),
                mock(PolicyRuleClient.class),
                mock(InstallmentPlanCalculator.class),
                mock(BankAccountEncryptionService.class),
                mock(com.fredy.credits_service.repository.CreditDocumentRepository.class),
                mock(com.fredy.credits_service.service.CreditMetrics.class));
        centralCredit.setId(1L);
        centralCredit.setOfficeCode("CENTRAL");
        when(repository.findWithInstallmentsById(1L)).thenReturn(Optional.of(centralCredit));
    }

    @Test
    void branchUserListsOnlyCreditsOfOwnOffice() {
        when(repository.findAllByOfficeCode("CENTRAL")).thenReturn(List.of(centralCredit));

        assertEquals(List.of(centralCredit), service.findAll("ASESOR_COMERCIAL", "CENTRAL"));
        verify(repository, never()).findAll();
    }

    @Test
    void nationalRoleListsCreditsOfAllOffices() {
        when(repository.findAll()).thenReturn(List.of(centralCredit));

        assertEquals(List.of(centralCredit), service.findAll("AUDITOR", null));
        verify(repository, never()).findAllByOfficeCode(anyString());
    }

    @Test
    void userWithoutOfficeAndWithoutNationalRoleCannotList() {
        assertForbidden(() -> service.findAll("CAJERO", null));
        assertForbidden(() -> service.findAll("ADMINISTRADOR_RRHH", " "));
        verify(repository, never()).findAll();
    }

    @Test
    void branchUserCanReadDetailOnlyInOwnOffice() {
        assertSame(centralCredit, service.findDetail(1L, "GERENTE_SUCURSAL", "CENTRAL"));
        assertForbidden(() -> service.findDetail(1L, "GERENTE_SUCURSAL", "NORTE"));
        assertForbidden(() -> service.findDetail(1L, "ASESOR_COMERCIAL", null));
    }

    @Test
    void nationalRoleCanReadDetailOfAnyOffice() {
        assertSame(centralCredit, service.findDetail(1L, "ANALISTA_CREDITO", null));
        assertSame(centralCredit, service.findDetail(1L, "OFICIAL_CUMPLIMIENTO", null));
    }

    @Test
    void riskEvaluationDetailUsesOfficeScopeBeforeCallingRisks() {
        RiskServiceClient risks = mock(RiskServiceClient.class);
        CreditRequestService scoped = new CreditRequestService(
                repository,
                mock(ClientDirectoryClient.class),
                mock(OfficeDirectoryClient.class),
                risks,
                mock(PolicyRuleClient.class),
                mock(InstallmentPlanCalculator.class),
                mock(BankAccountEncryptionService.class),
                mock(com.fredy.credits_service.repository.CreditDocumentRepository.class),
                mock(com.fredy.credits_service.service.CreditMetrics.class));

        assertForbidden(() -> scoped.riskEvaluationDetail(1L, "ASESOR_COMERCIAL", "NORTE"));
        verify(risks, never()).latestDetail(1L);

        scoped.riskEvaluationDetail(1L, "AUDITOR", null);
        verify(risks).latestDetail(1L);
    }

    private static void assertForbidden(org.junit.jupiter.api.function.Executable call) {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class, call);
        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }
}
