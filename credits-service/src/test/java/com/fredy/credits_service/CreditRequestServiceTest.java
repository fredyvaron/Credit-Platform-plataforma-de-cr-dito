package com.fredy.credits_service;

import com.fredy.credits_service.client.ClientDirectoryClient;
import com.fredy.credits_service.client.ClientInfo;
import com.fredy.credits_service.client.OfficeDirectoryClient;
import com.fredy.credits_service.client.OfficeInfo;
import com.fredy.credits_service.client.PolicyRuleClient;
import com.fredy.credits_service.client.PolicyRuleSnapshot;
import com.fredy.credits_service.client.RiskEvaluationInput;
import com.fredy.credits_service.client.RiskEvaluationSnapshot;
import com.fredy.credits_service.client.RiskServiceClient;
import com.fredy.credits_service.dto.CoDebtorRequest;
import com.fredy.credits_service.dto.ComplianceReviewRequest;
import com.fredy.credits_service.dto.CorrectCreditRequest;
import com.fredy.credits_service.dto.CreateCreditRequest;
import com.fredy.credits_service.dto.DisbursementRequest;
import com.fredy.credits_service.dto.CreditResponse;
import com.fredy.credits_service.entity.AmortizationMethod;
import com.fredy.credits_service.entity.ComplianceDecision;
import com.fredy.credits_service.entity.ComplianceStatus;
import com.fredy.credits_service.entity.CreditInstallment;
import com.fredy.credits_service.entity.CreditRequest;
import com.fredy.credits_service.entity.CreditStatus;
import com.fredy.credits_service.entity.FinancialDecision;
import com.fredy.credits_service.exception.RemoteServiceException;
import com.fredy.credits_service.repository.CreditRequestRepository;
import com.fredy.credits_service.service.CreditRequestService;
import com.fredy.credits_service.service.BankAccountEncryptionService;
import com.fredy.credits_service.service.InstallmentPlanCalculator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CreditRequestServiceTest {

    @Mock private CreditRequestRepository repository;
    @Mock private ClientDirectoryClient clientDirectory;
    @Mock private OfficeDirectoryClient officeDirectory;
    @Mock private RiskServiceClient riskService;
    @Mock private com.fredy.credits_service.repository.CreditDocumentRepository documents;
    @Mock private PolicyRuleClient policyRuleClient;
    @Mock private BankAccountEncryptionService bankAccountEncryptionService;
    @Spy private InstallmentPlanCalculator installmentPlanCalculator = new InstallmentPlanCalculator();
    @Mock private com.fredy.credits_service.service.CreditMetrics creditMetrics;

    @InjectMocks private CreditRequestService service;

    @Test
    void createCompletesRiskEvaluationAndFinancialPlan() {
        stubApprovedRisk();

        CreditRequest created = service.create(
                createRequest(null, BigDecimal.ZERO, false, false, null), "asesor", "ASESOR_COMERCIAL", "CENTRAL");

        assertEquals(10L, created.getId());
        assertEquals("asesor", created.getCreatedBy());
        assertEquals(CreditStatus.UNDER_RISK_REVIEW, created.getStatus());
        assertEquals(780, created.getRiskScore(), "guarda el score de buró, no un puntaje interno");
        assertEquals("GR2", created.getRiskGroup());
        assertEquals("APPROVED", created.getRiskResult());
        assertEquals(5L, created.getRiskEvaluationId());
        assertEquals("LOW", created.getClientRiskLevel());
        assertEquals("GERENTE_SUCURSAL", created.getRequiredApprovalRole());
        assertTrue(created.isApprovalOfficeScoped());
        assertEquals(AmortizationMethod.GERMAN, created.getAmortizationMethod());
        assertEquals(0, new BigDecimal("11.5000").compareTo(created.getAnnualInterestRate()));
        assertTrue(created.getTotalInterest().signum() > 0);
        assertEquals(0, created.getTotalPayable().compareTo(
                created.getRequestedAmount().add(created.getTotalInterest())));
        assertNull(created.getPlanFrozenAt());
        verify(creditMetrics).created();
    }

    @Test
    void disbursementStoresActorAndEncryptedAccountMetadata() {
        CreditRequest approved = new CreditRequest();
        approved.setId(55L);
        approved.setOfficeCode("CENTRAL");
        approved.setStatus(CreditStatus.APPROVED);
        approved.setRequestedAmount(new BigDecimal("5000000.00"));
        when(repository.findWithInstallmentsById(55L)).thenReturn(Optional.of(approved));
        stage("PASS");
        when(repository.save(approved)).thenReturn(approved);
        when(bankAccountEncryptionService.encrypt("123456789012")).thenReturn("encrypted-value");

        CreditRequest result = service.disburse(
                55L,
                new DisbursementRequest(
                        "Banco Ejemplo",
                        com.fredy.credits_service.entity.BankAccountType.SAVINGS,
                        "123456789012",
                        "TRX-123",
                        new BigDecimal("4900000.00")),
                "cajero",
                "CAJERO",
                "CENTRAL");

        assertEquals(CreditStatus.DISBURSED, result.getStatus());
        assertEquals("cajero", result.getDisbursedBy());
        assertTrue(result.getDisbursedAt() != null);
        assertEquals("encrypted-value", result.getEncryptedDisbursementAccountNumber());
        assertEquals("9012", result.getDisbursementAccountLastFour());
        assertEquals("**** 9012", result.getMaskedDisbursementAccountNumber());
        assertEquals("**** 9012", CreditResponse.from(result).maskedDisbursementAccountNumber());
        assertEquals("Banco Ejemplo", result.getDisbursementBankName());
        assertEquals("TRX-123", result.getDisbursementReference());
        assertEquals(0, new BigDecimal("4900000.00").compareTo(result.getNetDisbursementAmount()));
        verify(creditMetrics).disbursed();
    }

    @Test
    void createKeepsRequestedAmortizationMethod() {
        stubApprovedRisk();

        CreditRequest created = service.create(
                createRequest(AmortizationMethod.AMERICAN, BigDecimal.ZERO, false, false, null),
                "asesor", "ASESOR_COMERCIAL", "CENTRAL");

        assertEquals(CreditStatus.UNDER_RISK_REVIEW, created.getStatus());
        assertEquals(AmortizationMethod.AMERICAN, created.getAmortizationMethod());
        assertEquals(0, new BigDecimal("4000.00").compareTo(created.getInstallments().getLast().getPrincipal()));
        assertEquals(0, BigDecimal.ZERO.compareTo(created.getInstallments().getFirst().getPrincipal()));
    }

    @Test
    void createRejectsCreditWhenRiskRejects() {
        when(clientDirectory.findById(1L)).thenReturn(new ClientInfo(1L, "STANDARD", 8L, java.time.LocalDate.of(1990, 5, 17), "PERSONA_NATURAL", "1020304050"));
        when(officeDirectory.findById(8L)).thenReturn(new OfficeInfo(8L, "CENTRAL", "MEDIUM"));
        saveAssigningId(10L);
        when(riskService.evaluate(any(RiskEvaluationInput.class)))
                .thenReturn(new RiskEvaluationSnapshot(5L, 10, "REJECTED", "HIGH"));

        CreditRequest created = service.create(
                createRequest(null, BigDecimal.ZERO, false, false, null), "asesor", "ASESOR_COMERCIAL", "CENTRAL");

        assertEquals(CreditStatus.REJECTED, created.getStatus());
        assertEquals("REJECTED", created.getRiskResult());
        assertEquals(5L, created.getRiskEvaluationId());
        assertNull(created.getRequiredApprovalRole());
        verify(creditMetrics).rejected();
    }

    @Test
    void createIsBlockedWhenClientHasNoBirthDate() {
        when(clientDirectory.findById(1L)).thenReturn(new ClientInfo(1L, "STANDARD", 8L, null, "PERSONA_NATURAL", "1020304050"));

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> service.create(
                        createRequest(null, BigDecimal.ZERO, false, false, null), "asesor", "ASESOR_COMERCIAL", "CENTRAL"));

        assertTrue(exception.getMessage().contains("fecha de nacimiento"));
        verify(repository, never()).save(any(CreditRequest.class));
        verifyNoInteractions(riskService);
    }

    @Test
    void legalEntityWithoutBirthDateIsNotBlocked() {
        when(clientDirectory.findById(1L)).thenReturn(new ClientInfo(1L, "PYME", 8L, null, "PERSONA_JURIDICA", "900123456"));
        when(officeDirectory.findById(8L)).thenReturn(new OfficeInfo(8L, "CENTRAL", "MEDIUM"));
        saveAssigningId(10L);
        when(riskService.evaluate(any(RiskEvaluationInput.class)))
                .thenReturn(new RiskEvaluationSnapshot(5L, 10, "REJECTED", "HIGH"));

        CreditRequest created = service.create(
                createRequest(null, BigDecimal.ZERO, false, false, null), "asesor", "ASESOR_COMERCIAL", "CENTRAL");

        assertEquals(CreditStatus.REJECTED, created.getStatus());
    }

    @Test
    void createReturnsCreditForCorrectionWhenPolicyRulesFire() {
        when(clientDirectory.findById(1L)).thenReturn(new ClientInfo(
                1L, "STANDARD", 8L, java.time.LocalDate.of(2009, 1, 1), "PERSONA_NATURAL", "1020304050"));
        when(officeDirectory.findById(8L)).thenReturn(new OfficeInfo(8L, "CENTRAL", "MEDIUM"));
        saveAssigningId(10L);
        when(riskService.evaluate(any(RiskEvaluationInput.class))).thenReturn(new RiskEvaluationSnapshot(
                5L, 70, "RETURN_FOR_CORRECTION", "MEDIUM", java.util.List.of(
                        new RiskEvaluationSnapshot.FailedRule("AGE_MIN_18", "Edad mínima", "Debe tener 18 años"))));

        CreditRequest created = service.create(
                createRequest(null, BigDecimal.ZERO, false, false, null), "asesor", "ASESOR_COMERCIAL", "CENTRAL");

        assertEquals(CreditStatus.RETURNED_FOR_CORRECTION, created.getStatus());
        assertEquals("Debe tener 18 años", created.getRiskReturnReason());
        assertNull(created.getRequiredApprovalRole());
        org.mockito.Mockito.verifyNoInteractions(policyRuleClient);
        ArgumentCaptor<RiskEvaluationInput> input = ArgumentCaptor.forClass(RiskEvaluationInput.class);
        verify(riskService).evaluate(input.capture());
        assertEquals(1, input.getValue().attempt());
        assertEquals("1020304050", input.getValue().documentNumber());
        assertEquals(java.time.LocalDate.of(2009, 1, 1), input.getValue().birthDate());
        assertEquals(new BigDecimal("2000000.00"), input.getValue().monthlyIncome());
        assertEquals(10L, input.getValue().creditRequestId());
    }

    @Test
    void creatorResubmitsCorrectedCreditAsNewEvaluationAttempt() {
        CreditRequest returned = returnedCredit();
        when(repository.findWithInstallmentsById(10L)).thenReturn(Optional.of(returned));
        when(repository.save(any(CreditRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(clientDirectory.findById(1L)).thenReturn(new ClientInfo(
                1L, "STANDARD", 8L, java.time.LocalDate.of(1990, 5, 17), "PERSONA_NATURAL", "1020304050"));
        when(riskService.evaluate(any(RiskEvaluationInput.class))).thenReturn(new RiskEvaluationSnapshot(
                6L, 70, "RETURN_FOR_CORRECTION", "MEDIUM", java.util.List.of(
                        new RiskEvaluationSnapshot.FailedRule("GR_LOW_INCOME", "Ingreso", "Ingreso bajo"))));

        CreditRequest updated = service.resubmitAfterCorrection(10L, new CorrectCreditRequest(
                null, null, new BigDecimal("1800000.00"), null, null, "  Ingreso mal digitado  "),
                "asesor", "ASESOR_COMERCIAL", "CENTRAL");

        assertEquals(2, updated.getRiskAttempt());
        assertEquals(new BigDecimal("1800000.00"), updated.getMonthlyIncome());
        assertEquals("Ingreso mal digitado", updated.getCorrectionReason());
        assertEquals("asesor", updated.getCorrectedBy());
        assertEquals(CreditStatus.RETURNED_FOR_CORRECTION, updated.getStatus());
        assertEquals("Ingreso bajo", updated.getRiskReturnReason());
        ArgumentCaptor<RiskEvaluationInput> input = ArgumentCaptor.forClass(RiskEvaluationInput.class);
        verify(riskService).evaluate(input.capture());
        assertEquals(2, input.getValue().attempt());
        assertEquals(new BigDecimal("1800000.00"), input.getValue().monthlyIncome());
    }

    @Test
    void resubmitIsOnlyForCreatorAndReturnedCredits() {
        CreditRequest returned = returnedCredit();
        when(repository.findWithInstallmentsById(10L)).thenReturn(Optional.of(returned));
        CorrectCreditRequest correction = new CorrectCreditRequest(null, null, null, null, null, "Corrección");

        ResponseStatusException forbidden = assertThrows(ResponseStatusException.class,
                () -> service.resubmitAfterCorrection(10L, correction, "otro-asesor", "ASESOR_COMERCIAL", "CENTRAL"));
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());

        returned.setStatus(CreditStatus.UNDER_RISK_REVIEW);
        assertThrows(IllegalStateException.class,
                () -> service.resubmitAfterCorrection(10L, correction, "asesor", "ASESOR_COMERCIAL", "CENTRAL"));
        verify(repository, never()).save(any(CreditRequest.class));
        org.mockito.Mockito.verifyNoInteractions(riskService);
    }

    private static CreditRequest returnedCredit() {
        CreditRequest credit = new CreditRequest();
        credit.setId(10L);
        credit.setClientId(1L);
        credit.setCreatedBy("asesor");
        credit.setStatus(CreditStatus.RETURNED_FOR_CORRECTION);
        credit.setRequestedAmount(new BigDecimal("4000.00"));
        credit.setTermMonths(12);
        credit.setMonthlyIncome(new BigDecimal("1000000.00"));
        credit.setOfficeCode("CENTRAL");
        credit.setRiskAttempt(1);
        return credit;
    }

    @Test
    void createLeavesPendingRiskWhenRemoteEvaluationFails() {
        when(clientDirectory.findById(1L)).thenReturn(new ClientInfo(1L, "STANDARD", 8L, java.time.LocalDate.of(1990, 5, 17), "PERSONA_NATURAL", "1020304050"));
        when(officeDirectory.findById(8L)).thenReturn(new OfficeInfo(8L, "CENTRAL", "MEDIUM"));
        saveAssigningId(10L);
        when(riskService.evaluate(any(RiskEvaluationInput.class)))
                .thenThrow(new RemoteServiceException(HttpStatus.BAD_GATEWAY, "sin riesgo"));

        RemoteServiceException exception = assertThrows(RemoteServiceException.class,
                () -> service.create(
                        createRequest(null, BigDecimal.ZERO, false, false, null),
                        "asesor", "ASESOR_COMERCIAL", "CENTRAL"));

        assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatus());
        assertTrue(exception.getMessage().contains("PENDING_RISK"));
        assertTrue(exception.getMessage().contains("/api/credits/10/retry-risk"));
        ArgumentCaptor<CreditRequest> savedCredit = ArgumentCaptor.forClass(CreditRequest.class);
        verify(repository).save(savedCredit.capture());
        assertEquals(10L, savedCredit.getValue().getId());
        assertEquals(CreditStatus.PENDING_RISK, savedCredit.getValue().getStatus());
    }

    @Test
    void branchAdviserCannotCreateCreditForClientOfAnotherOffice() {
        when(clientDirectory.findById(1L)).thenReturn(new ClientInfo(
                1L, "STANDARD", 9L, java.time.LocalDate.of(1990, 5, 17), "PERSONA_NATURAL", "1020304050"));
        when(officeDirectory.findById(9L)).thenReturn(new OfficeInfo(9L, "NORTE", "MEDIUM"));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.create(createRequest(null, BigDecimal.ZERO, false, false, null),
                        "asesor", "ASESOR_COMERCIAL", "CENTRAL"));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(repository, org.mockito.Mockito.never()).save(any(CreditRequest.class));
    }

    @Test
    void retryAndResubmitRequireTheCreditOffice() {
        CreditRequest pending = new CreditRequest();
        pending.setStatus(CreditStatus.PENDING_RISK);
        pending.setCreatedBy("asesor");
        pending.setOfficeCode("NORTE");
        when(repository.findWithInstallmentsById(1L)).thenReturn(Optional.of(pending));
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> service.retryRiskEvaluation(1L, "asesor", "ASESOR_COMERCIAL", "CENTRAL")).getStatusCode());

        CreditRequest returned = returnedCredit();
        returned.setOfficeCode("NORTE");
        when(repository.findWithInstallmentsById(10L)).thenReturn(Optional.of(returned));
        CorrectCreditRequest correction = new CorrectCreditRequest(null, null, null, null, null, "Dato corregido");
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> service.resubmitAfterCorrection(10L, correction, "asesor", "ASESOR_COMERCIAL", "CENTRAL"))
                .getStatusCode());
    }

    @Test
    void branchRoleWithoutOfficeInTokenCannotOperate() {
        CreditRequest approved = new CreditRequest();
        approved.setStatus(CreditStatus.APPROVED);
        approved.setOfficeCode("CENTRAL");
        when(repository.findWithInstallmentsById(55L)).thenReturn(Optional.of(approved));

        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> service.disburse(55L, null, "cajero", "CAJERO", null)).getStatusCode());
    }

    @Test
    void retryRejectsCreditNotPendingRisk() {
        CreditRequest credit = new CreditRequest();
        credit.setStatus(CreditStatus.UNDER_RISK_REVIEW);
        when(repository.findWithInstallmentsById(1L)).thenReturn(Optional.of(credit));

        assertThrows(IllegalStateException.class,
                () -> service.retryRiskEvaluation(1L, "asesor", "ASESOR_COMERCIAL", "CENTRAL"));
    }

    @Test
    void retryEnforcesCreatorForSalesRole() {
        CreditRequest credit = new CreditRequest();
        credit.setStatus(CreditStatus.PENDING_RISK);
        credit.setCreatedBy("otro");
        when(repository.findWithInstallmentsById(1L)).thenReturn(Optional.of(credit));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.retryRiskEvaluation(1L, "asesor", "ASESOR_COMERCIAL", "CENTRAL"));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }

    @Test
    void approveRequiresRiskEvaluation() {
        CreditRequest credit = new CreditRequest();
        credit.setStatus(CreditStatus.CREATED);
        when(repository.findWithInstallmentsById(1L)).thenReturn(Optional.of(credit));

        assertThrows(IllegalStateException.class,
                () -> service.approve(1L, "gerente", "GERENTE_SUCURSAL", "CENTRAL", null));
    }

    @Test
    void approveRequiresExactRole() {
        CreditRequest credit = underReview();
        when(repository.findWithInstallmentsById(1L)).thenReturn(Optional.of(credit));
        stage("PASS");

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.approve(1L, "analista", "ANALISTA_CREDITO", "CENTRAL", null));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }

    @Test
    void approveRejectsDifferentOfficeForScopedRule() {
        CreditRequest credit = underReview();
        when(repository.findWithInstallmentsById(1L)).thenReturn(Optional.of(credit));
        stage("PASS");

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.approve(1L, "gerente", "GERENTE_SUCURSAL", "NORTE", null));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }

    @Test
    void approveUsesStoredRuleAndAuditsApprover() {
        CreditRequest credit = underReview();
        when(repository.findWithInstallmentsById(1L)).thenReturn(Optional.of(credit));
        stage("PASS");
        when(repository.save(credit)).thenReturn(credit);

        CreditRequest approved = service.approve(
                1L, "gerente", "GERENTE_SUCURSAL", "CENTRAL", null);

        assertEquals(CreditStatus.APPROVED, approved.getStatus());
        assertEquals("gerente", approved.getApprovedBy());
        assertFalse(approved.isOverrideApplied());
        assertNull(approved.getApprovalReason());
        assertTrue(approved.getApprovedAt() != null);
        assertTrue(approved.getPlanFrozenAt() != null);
        assertEquals(12, approved.getInstallments().size());
        assertEquals(approved.getApprovedAt(), approved.getPlanFrozenAt());
        verify(creditMetrics).approved();
    }

    @Test
    void riskManagerOverrideRequiresReason() {
        CreditRequest credit = underReview();
        when(repository.findWithInstallmentsById(1L)).thenReturn(Optional.of(credit));
        stage("PASS");

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.approve(1L, "riesgo", "GERENTE_RIESGO", "NORTE", " "));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void riskManagerCanOverrideWithAuditedReason() {
        CreditRequest credit = underReview();
        when(repository.findWithInstallmentsById(1L)).thenReturn(Optional.of(credit));
        stage("PASS");
        when(repository.save(credit)).thenReturn(credit);

        CreditRequest approved = service.approve(
                1L, "riesgo", "GERENTE_RIESGO", "NORTE", "Excepcion aprobada por comite");

        assertEquals(CreditStatus.APPROVED, approved.getStatus());
        assertTrue(approved.isOverrideApplied());
        assertEquals("Excepcion aprobada por comite", approved.getApprovalReason());
        assertEquals("riesgo", approved.getApprovedBy());
    }

    @Test
    void createLeavesCreditPendingCoDebtorAfterRiskEvaluation() {
        stubApprovedRisk();

        CreditRequest created = service.create(
                createRequest(null, BigDecimal.ZERO, false, false, null, "1000000.00"),
                "asesor", "ASESOR_COMERCIAL", "CENTRAL");

        assertEquals(CreditStatus.PENDING_CO_DEBTOR, created.getStatus());
        assertEquals(780, created.getRiskScore());
        assertEquals("APPROVED", created.getRiskResult());
        assertEquals("GERENTE_SUCURSAL", created.getRequiredApprovalRole());
        assertEquals(FinancialDecision.CO_DEBTOR_REQUIRED, created.getFinancialDecision());
        assertEquals(ComplianceStatus.NOT_REQUIRED, created.getComplianceStatus());
    }

    @Test
    void createLeavesCreditUnderComplianceReviewForPep() {
        stubApprovedRisk();

        CreditRequest created = service.create(
                createRequest(null, BigDecimal.ZERO, true, false, null), "asesor", "ASESOR_COMERCIAL", "CENTRAL");

        assertEquals(CreditStatus.UNDER_COMPLIANCE_REVIEW, created.getStatus());
        assertEquals(780, created.getRiskScore());
        assertEquals("APPROVED", created.getRiskResult());
        assertTrue(created.isComplianceRequired());
        assertEquals(ComplianceStatus.PENDING, created.getComplianceStatus());
    }

    @Test
    void createLeavesCreditUnderComplianceReviewForForeignTaxResident() {
        stubApprovedRisk();

        CreditRequest created = service.create(
                createRequest(null, BigDecimal.ZERO, false, true, null), "asesor", "ASESOR_COMERCIAL", "CENTRAL");

        assertEquals(CreditStatus.UNDER_COMPLIANCE_REVIEW, created.getStatus());
        assertEquals(780, created.getRiskScore());
        assertEquals("APPROVED", created.getRiskResult());
        assertTrue(created.isComplianceRequired());
        assertEquals(ComplianceStatus.PENDING, created.getComplianceStatus());
    }

    @Test
    void createLeavesCreditUnderComplianceReviewForCoDebtorPep() {
        stubApprovedRisk();

        CoDebtorRequest coDebtor = new CoDebtorRequest(
                "Codeudor Demo",
                "CC-2",
                new BigDecimal("2000000.00"),
                BigDecimal.ZERO,
                "soportes/codeudor.pdf",
                true,
                true,
                false);

        CreditRequest created = service.create(
                createRequest(null, BigDecimal.ZERO, false, false, coDebtor), "asesor", "ASESOR_COMERCIAL", "CENTRAL");

        assertEquals(CreditStatus.UNDER_COMPLIANCE_REVIEW, created.getStatus());
        assertEquals(780, created.getRiskScore());
        assertEquals("APPROVED", created.getRiskResult());
        assertTrue(created.isComplianceRequired());
        assertEquals(ComplianceStatus.PENDING, created.getComplianceStatus());
    }

    @Test
    void addCoDebtorReevaluatesCapacityAndReturnsToRiskReview() {
        CreditRequest credit = pendingCoDebtor();
        when(repository.findWithInstallmentsById(1L)).thenReturn(Optional.of(credit));
        when(repository.save(credit)).thenReturn(credit);

        CreditRequest updated = service.addCoDebtor(
                1L,
                new CoDebtorRequest(
                        "Codeudor Demo",
                        "CC-2",
                        new BigDecimal("2000000.00"),
                        BigDecimal.ZERO,
                        "soportes/codeudor.pdf",
                        true,
                        false,
                        false),
                "asesor",
                "ASESOR_COMERCIAL");

        assertTrue(updated.isCoDebtorUsed());
        assertEquals(CreditStatus.UNDER_RISK_REVIEW, updated.getStatus());
        assertEquals(FinancialDecision.PASS, updated.getFinancialDecision());
        assertTrue(updated.getMonthlyPayment().compareTo(new BigDecimal("2000000.00")) < 0);
        assertEquals(0, new BigDecimal("2000000.00").compareTo(updated.getCoDebtorMonthlyIncome()));
    }

    @Test
    void addCoDebtorFailsWhenCombinedCapacityIsStillInsufficient() {
        CreditRequest credit = pendingCoDebtor();
        when(repository.findWithInstallmentsById(1L)).thenReturn(Optional.of(credit));
        when(repository.save(credit)).thenReturn(credit);

        CreditRequest updated = service.addCoDebtor(
                1L,
                new CoDebtorRequest(
                        "Codeudor Demo",
                        "CC-2",
                        new BigDecimal("100000.00"),
                        BigDecimal.ZERO,
                        "soportes/codeudor.pdf",
                        true,
                        false,
                        false),
                "asesor",
                "ASESOR_COMERCIAL");

        assertEquals(CreditStatus.REJECTED, updated.getStatus());
        assertEquals(FinancialDecision.FAILED, updated.getFinancialDecision());
    }

    @Test
    void rejectRequiresReasonAndStoresAuditFromAuthenticatedActor() {
        CreditRequest credit = underReview();
        when(repository.findWithInstallmentsById(1L)).thenReturn(Optional.of(credit));
        when(repository.save(credit)).thenReturn(credit);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.reject(1L, "analista", "ANALISTA_CREDITO", "CENTRAL", "  "));
        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());

        CreditRequest rejected = service.reject(
                1L, "analista", "ANALISTA_CREDITO", "CENTRAL", "  Información incompleta  ");

        assertEquals(CreditStatus.REJECTED, rejected.getStatus());
        assertEquals("analista", rejected.getRejectedBy());
        assertTrue(rejected.getRejectedAt() != null);
        assertEquals("Información incompleta", rejected.getRejectionReason());
        verify(creditMetrics).rejected();
    }

    @Test
    void onlyRiskManagerCanRejectAnApprovedCredit() {
        CreditRequest credit = underReview();
        credit.setStatus(CreditStatus.APPROVED);
        when(repository.findWithInstallmentsById(1L)).thenReturn(Optional.of(credit));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.reject(
                        1L, "analista", "ANALISTA_CREDITO", "CENTRAL", "Motivo válido"));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(repository, never()).save(any(CreditRequest.class));
    }

    @Test
    void riskManagerCanRejectAnApprovedCredit() {
        CreditRequest credit = underReview();
        credit.setStatus(CreditStatus.APPROVED);
        when(repository.findWithInstallmentsById(1L)).thenReturn(Optional.of(credit));
        when(repository.save(credit)).thenReturn(credit);

        CreditRequest rejected = service.reject(
                1L, "gerente-riesgo", "GERENTE_RIESGO", "NORTE", "Revisión extraordinaria");

        assertEquals(CreditStatus.REJECTED, rejected.getStatus());
        assertEquals("gerente-riesgo", rejected.getRejectedBy());
        assertEquals("Revisión extraordinaria", rejected.getRejectionReason());
    }

    @Test
    void branchManagerCannotRejectCreditOutsideItsOffice() {
        CreditRequest credit = underReview();
        when(repository.findWithInstallmentsById(1L)).thenReturn(Optional.of(credit));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.reject(
                        1L,
                        "gerente",
                        "GERENTE_SUCURSAL",
                        "NORTE",
                        "Revisión regional"));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(repository, never()).save(any(CreditRequest.class));
    }

    @Test
    void approveIsBlockedUntilComplianceApproves() {
        CreditRequest credit = underReview();
        credit.setComplianceRequired(true);
        credit.setComplianceStatus(ComplianceStatus.PENDING);
        credit.setStatus(CreditStatus.UNDER_COMPLIANCE_REVIEW);
        when(repository.findWithInstallmentsById(1L)).thenReturn(Optional.of(credit));

        assertThrows(IllegalStateException.class,
                () -> service.approve(1L, "gerente", "GERENTE_SUCURSAL", "CENTRAL", null));
    }

    @Test
    void complianceOfficerApprovalReturnsCreditToRiskReview() {
        CreditRequest credit = underReview();
        credit.setComplianceRequired(true);
        credit.setComplianceStatus(ComplianceStatus.PENDING);
        credit.setStatus(CreditStatus.UNDER_COMPLIANCE_REVIEW);
        when(repository.findWithInstallmentsById(1L)).thenReturn(Optional.of(credit));
        when(repository.save(credit)).thenReturn(credit);

        CreditRequest reviewed = service.reviewCompliance(
                1L,
                new ComplianceReviewRequest(ComplianceDecision.APPROVED, "Sin hallazgos"),
                "cumplimiento",
                "OFICIAL_CUMPLIMIENTO");

        assertEquals(CreditStatus.UNDER_RISK_REVIEW, reviewed.getStatus());
        assertEquals(ComplianceStatus.APPROVED, reviewed.getComplianceStatus());
        assertEquals("cumplimiento", reviewed.getComplianceReviewedBy());
        assertTrue(reviewed.getComplianceReviewedAt() != null);
    }

    @Test
    void complianceRejectionRequiresReason() {
        CreditRequest credit = underReview();
        credit.setComplianceRequired(true);
        credit.setComplianceStatus(ComplianceStatus.PENDING);
        credit.setStatus(CreditStatus.UNDER_COMPLIANCE_REVIEW);
        when(repository.findWithInstallmentsById(1L)).thenReturn(Optional.of(credit));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.reviewCompliance(
                        1L,
                        new ComplianceReviewRequest(ComplianceDecision.REJECTED, " "),
                        "cumplimiento",
                        "OFICIAL_CUMPLIMIENTO"));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void nonComplianceRoleCannotReviewCompliance() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.reviewCompliance(
                        1L,
                        new ComplianceReviewRequest(ComplianceDecision.APPROVED, null),
                        "gerente",
                        "GERENTE_SUCURSAL"));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(repository, never()).findWithInstallmentsById(any());
    }

    private void stubApprovedRisk() {
        when(clientDirectory.findById(1L)).thenReturn(new ClientInfo(1L, "STANDARD", 8L, java.time.LocalDate.of(1990, 5, 17), "PERSONA_NATURAL", "1020304050"));
        when(officeDirectory.findById(8L)).thenReturn(new OfficeInfo(8L, "CENTRAL", "MEDIUM"));
        saveAssigningId(10L);
        when(riskService.evaluate(any(RiskEvaluationInput.class)))
                .thenReturn(new RiskEvaluationSnapshot(5L, null, "APPROVED", "LOW", java.util.List.of(), 780, "GR2"));
        when(policyRuleClient.resolve(
                new BigDecimal("4000.00"), "CENTRAL", "MEDIUM", "LOW"))
                .thenReturn(rule(AmortizationMethod.GERMAN, new BigDecimal("11.5")));
    }

    private CreateCreditRequest createRequest(
            AmortizationMethod method,
            BigDecimal otherObligations,
            boolean pep,
            boolean foreignTaxResident,
            CoDebtorRequest coDebtor) {
        return createRequest(
                method, otherObligations, pep, foreignTaxResident, coDebtor, "2000000.00");
    }

    private CreateCreditRequest createRequest(
            AmortizationMethod method,
            BigDecimal otherObligations,
            boolean pep,
            boolean foreignTaxResident,
            CoDebtorRequest coDebtor,
            String monthlyIncome) {
        return new CreateCreditRequest(
                1L,
                new BigDecimal("4000.00"),
                12,
                method,
                new BigDecimal(monthlyIncome),
                otherObligations,
                "soportes/ingreso.pdf",
                pep,
                foreignTaxResident,
                coDebtor);
    }

    private PolicyRuleSnapshot rule(AmortizationMethod method, BigDecimal rate) {
        return new PolicyRuleSnapshot(
                1L,
                2L,
                "GERENTE_SUCURSAL",
                true,
                method,
                rate,
                new BigDecimal("1750905.00"),
                new BigDecimal("30.00"),
                new BigDecimal("40.00"),
                true);
    }

    private CreditRequest pendingCoDebtor() {
        CreditRequest credit = underReview();
        credit.setCreatedBy("asesor");
        credit.setStatus(CreditStatus.PENDING_CO_DEBTOR);
        credit.setFinancialDecision(FinancialDecision.CO_DEBTOR_REQUIRED);
        credit.setMonthlyIncome(new BigDecimal("1000000.00"));
        credit.setPolicyMinimumMonthlyIncome(new BigDecimal("1750905.00"));
        credit.setPolicyMaxPaymentToIncomeRatio(new BigDecimal("30.00"));
        credit.setPolicyMaxDebtToIncomeRatio(new BigDecimal("40.00"));
        credit.setPolicyRequireCodebtorBelowMinimumIncome(true);
        CreditInstallment installment = new CreditInstallment();
        installment.setInstallmentNumber(1);
        installment.setTotal(new BigDecimal("400.00"));
        credit.addInstallment(installment);
        return credit;
    }

    /** Resultado de las reglas de etapa que devuelve risks (sin roles para PASS y BLOCK). */
    private void stage(String outcome, String... roles) {
        org.mockito.Mockito.lenient().when(clientDirectory.findById(org.mockito.ArgumentMatchers.nullable(Long.class)))
                .thenReturn(new ClientInfo(1L, "STANDARD", 8L, java.time.LocalDate.of(1990, 5, 17),
                        "PERSONA_NATURAL", "1020304050"));
        when(riskService.evaluateStage(any())).thenReturn(new com.fredy.credits_service.client.StageEvaluationResult(
                9L, 1L, "APPROVAL", outcome, List.of(roles), 1L, 6, "GR4", 550, "x", "y", null,
                List.of(new com.fredy.credits_service.client.StageEvaluationResult.Condition(
                        "HIGH_GROUP", "Grupo alto", "Grupo de riesgo alto", "REQUIRE_ROLE", null,
                        "RISK_GROUP", "Grupo", "IN", "GR4", "GR4", null))));
    }

    @Test
    void approvalStageRuleBlocksApproval() {
        CreditRequest credit = underReview();
        when(repository.findWithInstallmentsById(1L)).thenReturn(Optional.of(credit));
        stage("BLOCK");

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> service.approve(1L, "gerente", "GERENTE_SUCURSAL", "CENTRAL", null));

        assertTrue(exception.getMessage().contains("Grupo de riesgo alto"));
        verify(repository, never()).save(any());
    }

    @Test
    void approvalStageRuleEscalatesTheRequiredRole() {
        CreditRequest credit = underReview();
        when(repository.findWithInstallmentsById(1L)).thenReturn(Optional.of(credit));
        stage("REQUIRE_ROLE", "ANALISTA_RIESGOS");

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.approve(1L, "gerente", "GERENTE_SUCURSAL", "CENTRAL", null));
        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        assertTrue(exception.getReason().contains("ANALISTA_RIESGOS"));

        when(repository.save(credit)).thenReturn(credit);
        CreditRequest approved = service.approve(1L, "analista", "ANALISTA_RIESGOS", "CENTRAL", null);
        assertEquals(CreditStatus.APPROVED, approved.getStatus());
        assertFalse(approved.isOverrideApplied());
    }

    @Test
    void riskManagerOverridingStageRoleNeedsReason() {
        CreditRequest credit = underReview();
        when(repository.findWithInstallmentsById(1L)).thenReturn(Optional.of(credit));
        stage("REQUIRE_ROLE", "ANALISTA_RIESGOS");

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service.approve(1L, "riesgo", "GERENTE_RIESGO", "CENTRAL", null)).getStatusCode());
    }

    @Test
    void disbursementStageRuleBlocksDisbursement() {
        CreditRequest approved = new CreditRequest();
        approved.setId(55L);
        approved.setOfficeCode("CENTRAL");
        approved.setStatus(CreditStatus.APPROVED);
        when(repository.findWithInstallmentsById(55L)).thenReturn(Optional.of(approved));
        stage("BLOCK");

        assertThrows(IllegalStateException.class,
                () -> service.disburse(55L, null, "cajero", "CAJERO", "CENTRAL"));
        assertEquals(CreditStatus.APPROVED, approved.getStatus());
    }

    @Test
    void createWithExistingIdempotencyKeyReturnsOriginalCredit() {
        CreditRequest existing = new CreditRequest();
        existing.setId(99L);
        existing.setCreatedBy("asesor");
        when(repository.findByIdempotencyKey("key-1")).thenReturn(Optional.of(existing));

        CreditRequest result = service.create(
                createRequest(null, BigDecimal.ZERO, false, false, null),
                "asesor", "ASESOR_COMERCIAL", "CENTRAL", "key-1");

        assertEquals(99L, result.getId());
        verify(repository, never()).save(any(CreditRequest.class));
        verifyNoInteractions(clientDirectory, riskService);
    }

    @Test
    void createWithIdempotencyKeyFromAnotherCreatorIsRejected() {
        CreditRequest existing = new CreditRequest();
        existing.setId(99L);
        existing.setCreatedBy("otro");
        when(repository.findByIdempotencyKey("key-1")).thenReturn(Optional.of(existing));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.create(
                        createRequest(null, BigDecimal.ZERO, false, false, null),
                        "asesor", "ASESOR_COMERCIAL", "CENTRAL", "key-1"));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(repository, never()).save(any(CreditRequest.class));
    }

    /** Regresión defecto 1: un reintento tras un 503/arranque en frío debe devolver la misma fila. */
    @Test
    void createPersistsIdempotencyKeySoRetryAfterTransientFailureReturnsSameCredit() {
        when(clientDirectory.findById(1L)).thenReturn(new ClientInfo(
                1L, "STANDARD", 8L, java.time.LocalDate.of(1990, 5, 17), "PERSONA_NATURAL", "1020304050"));
        when(officeDirectory.findById(8L)).thenReturn(new OfficeInfo(8L, "CENTRAL", "MEDIUM"));
        saveAssigningId(10L);
        when(riskService.evaluate(any(RiskEvaluationInput.class)))
                .thenThrow(new RemoteServiceException(HttpStatus.BAD_GATEWAY, "sin riesgo"));

        assertThrows(RemoteServiceException.class,
                () -> service.create(
                        createRequest(null, BigDecimal.ZERO, false, false, null),
                        "asesor", "ASESOR_COMERCIAL", "CENTRAL", "cold-start-key"));

        ArgumentCaptor<CreditRequest> saved = ArgumentCaptor.forClass(CreditRequest.class);
        verify(repository).save(saved.capture());
        assertEquals(10L, saved.getValue().getId());
        assertEquals(CreditStatus.PENDING_RISK, saved.getValue().getStatus());
        assertEquals("cold-start-key", saved.getValue().getIdempotencyKey(),
                "la clave debe persistirse antes de evaluar el riesgo para que el reintento sea seguro");

        when(repository.findByIdempotencyKey("cold-start-key"))
                .thenReturn(Optional.of(saved.getValue()));

        CreditRequest retried = service.create(
                createRequest(null, BigDecimal.ZERO, false, false, null),
                "asesor", "ASESOR_COMERCIAL", "CENTRAL", "cold-start-key");

        assertEquals(10L, retried.getId());
        verify(repository, times(1)).save(any(CreditRequest.class));
    }

    /** Regresión defecto 2: una clave duplicada concurrente no debe crear una segunda fila. */
    @Test
    void createPropagatesUniqueConstraintViolationInsteadOfSavingDuplicate() {
        when(clientDirectory.findById(1L)).thenReturn(new ClientInfo(
                1L, "STANDARD", 8L, java.time.LocalDate.of(1990, 5, 17), "PERSONA_NATURAL", "1020304050"));
        when(officeDirectory.findById(8L)).thenReturn(new OfficeInfo(8L, "CENTRAL", "MEDIUM"));
        when(repository.save(any(CreditRequest.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate idempotency_key"));

        assertThrows(DataIntegrityViolationException.class,
                () -> service.create(
                        createRequest(null, BigDecimal.ZERO, false, false, null),
                        "asesor", "ASESOR_COMERCIAL", "CENTRAL", "same-key"));

        verify(repository, times(1)).save(any(CreditRequest.class));
        verifyNoInteractions(riskService);
    }

    @Test
    void repeatedDisbursementReturnsExistingWithoutSavingAgain() {
        CreditRequest disbursed = new CreditRequest();
        disbursed.setId(55L);
        disbursed.setOfficeCode("CENTRAL");
        disbursed.setStatus(CreditStatus.DISBURSED);
        when(repository.findWithInstallmentsById(55L)).thenReturn(Optional.of(disbursed));

        CreditRequest result = service.disburse(55L, null, "cajero", "CAJERO", "CENTRAL");

        assertEquals(CreditStatus.DISBURSED, result.getStatus());
        verify(repository, never()).save(any(CreditRequest.class));
    }

    private CreditRequest underReview() {
        CreditRequest credit = new CreditRequest();
        credit.setRequestedAmount(new BigDecimal("4000.00"));
        credit.setTermMonths(12);
        credit.setStatus(CreditStatus.UNDER_RISK_REVIEW);
        credit.setRiskEvaluationId(5L);
        credit.setRiskScore(780);
        credit.setRiskResult("APPROVED");
        credit.setClientRiskLevel("LOW");
        credit.setOfficeCode("CENTRAL");
        credit.setOfficeRiskLevel("MEDIUM");
        credit.setRequiredApprovalRole("GERENTE_SUCURSAL");
        credit.setApprovalOfficeScoped(true);
        credit.setAmortizationMethod(AmortizationMethod.FRENCH);
        credit.setAnnualInterestRate(new BigDecimal("12.0000"));
        credit.setMonthlyIncome(new BigDecimal("2000000.00"));
        credit.setFinancialDecision(FinancialDecision.PASS);
        credit.setComplianceStatus(ComplianceStatus.NOT_REQUIRED);
        return credit;
    }

    private void saveAssigningId(long id) {
        when(repository.save(any(CreditRequest.class))).thenAnswer(invocation -> {
            CreditRequest credit = invocation.getArgument(0);
            if (credit.getId() == null) {
                credit.setId(id);
            }
            return credit;
        });
    }
}
