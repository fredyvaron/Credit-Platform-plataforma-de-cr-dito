package com.fredy.credits_service;

import com.fredy.credits_service.entity.AmortizationMethod;
import com.fredy.credits_service.entity.CreditInstallment;
import com.fredy.credits_service.entity.CreditDocument;
import com.fredy.credits_service.entity.CreditDocumentType;
import com.fredy.credits_service.entity.CreditRequest;
import com.fredy.credits_service.entity.ComplianceStatus;
import com.fredy.credits_service.entity.CreditStatus;
import com.fredy.credits_service.entity.FinancialDecision;
import com.fredy.credits_service.repository.CreditRequestRepository;
import com.fredy.credits_service.repository.CreditDocumentRepository;
import com.fredy.credits_service.service.CreditRequestService;
import com.fredy.credits_service.service.InstallmentPlan;
import com.fredy.credits_service.service.InstallmentPlanCalculator;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CreditsPersistenceTest {

    private static final String DB_URL = System.getProperty(
            "test.db.url", "jdbc:postgresql://localhost:5432/credit_credits_test");
    private static final String DB_USER = System.getProperty("test.db.user", "credits_user");
    private static final String DB_PASSWORD = System.getProperty("test.db.password", "credits_pass");

    @Test
    void liquibaseCreatesSchemaAndDataSurvivesRestart() {
        try (ConfigurableApplicationContext first = start(true)) {
            CreditRequestRepository repository = first.getBean(CreditRequestRepository.class);
            CreditRequest credit = new CreditRequest();
            credit.setClientId(1L);
            credit.setRequestedAmount(new BigDecimal("10000.00"));
            credit.setTermMonths(12);
            credit.setStatus(CreditStatus.REJECTED);
            credit.setCreatedBy("asesor");
            credit.setRejectedBy("analista");
            credit.setRejectedAt(java.time.Instant.parse("2026-10-26T20:00:00Z"));
            credit.setRejectionReason("Documentación incompleta");
            repository.saveAndFlush(credit);

            assertTrue(repository.findAll().stream()
                    .anyMatch(saved -> saved.getClientId().equals(1L)));

            CreditRequest invalid = new CreditRequest();
            invalid.setClientId(2L);
            invalid.setRequestedAmount(BigDecimal.ZERO);
            invalid.setTermMonths(12);
            invalid.setStatus(CreditStatus.CREATED);
            assertThrows(DataIntegrityViolationException.class, () -> repository.saveAndFlush(invalid));
        }

        try (ConfigurableApplicationContext second = start(false)) {
            CreditRequestRepository repository = second.getBean(CreditRequestRepository.class);
            assertEquals(1, repository.count());
            CreditRequest saved = repository.findAll().getFirst();
            assertEquals(1L, saved.getClientId());
            assertEquals(CreditStatus.REJECTED, saved.getStatus());
            assertEquals(0, new BigDecimal("10000.00").compareTo(saved.getRequestedAmount()));
            assertEquals("analista", saved.getRejectedBy());
            assertEquals(java.time.Instant.parse("2026-10-26T20:00:00Z"), saved.getRejectedAt());
            assertEquals("Documentación incompleta", saved.getRejectionReason());
        }
    }

    @Test
    void approvalReplacesPreviewInstallmentsWithoutUniqueViolation() {
        try (ConfigurableApplicationContext context = start(true)) {
            CreditRequestRepository repository = context.getBean(CreditRequestRepository.class);
            CreditRequestService service = context.getBean(CreditRequestService.class);
            InstallmentPlanCalculator calculator = context.getBean(InstallmentPlanCalculator.class);

            CreditRequest credit = new CreditRequest();
            credit.setClientId(1L);
            credit.setRequestedAmount(new BigDecimal("1200.00"));
            credit.setTermMonths(12);
            credit.setStatus(CreditStatus.UNDER_RISK_REVIEW);
            credit.setCreatedBy("asesor");
            credit.setRiskScore(780);
            credit.setRiskGroup("GR2");
            credit.setRiskEvaluationId(1L);
            credit.setRiskResult("APPROVED");
            credit.setClientRiskLevel("MEDIUM");
            credit.setOfficeId(1L);
            credit.setOfficeCode("CENTRAL");
            credit.setOfficeRiskLevel("MEDIUM");
            credit.setRequiredApprovalRole("ANALISTA_RIESGOS");
            credit.setAmortizationMethod(AmortizationMethod.FRENCH);
            credit.setAnnualInterestRate(new BigDecimal("18.00"));
            credit.setMonthlyIncome(new BigDecimal("2000000.00"));
            credit.setOtherMonthlyObligations(BigDecimal.ZERO);
            credit.setFinancialDecision(FinancialDecision.PASS);
            credit.setComplianceStatus(ComplianceStatus.NOT_REQUIRED);

            InstallmentPlan preview = calculator.calculate(
                    credit.getRequestedAmount(),
                    credit.getTermMonths(),
                    credit.getAnnualInterestRate(),
                    credit.getAmortizationMethod(),
                    LocalDate.of(2026, 10, 1));
            preview.installments().forEach(planned -> {
                CreditInstallment installment = new CreditInstallment();
                installment.setInstallmentNumber(planned.installmentNumber());
                installment.setDueDate(planned.dueDate());
                installment.setOpeningBalance(planned.openingBalance());
                installment.setPrincipal(planned.principal());
                installment.setInterest(planned.interest());
                installment.setTotal(planned.total());
                installment.setClosingBalance(planned.closingBalance());
                credit.addInstallment(installment);
            });
            credit.setTotalInterest(preview.totalInterest());
            credit.setTotalPayable(preview.totalPayable());
            credit.setFirstDueDate(preview.firstDueDate());
            credit.setFinalDueDate(preview.finalDueDate());
            CreditRequest saved = repository.saveAndFlush(credit);

            // Aprobar consulta clients y risks (reglas de la etapa); aquí se simulan y se aprueba
            // dentro de una transacción real, como lo hace el proxy del servicio.
            com.fredy.credits_service.client.ClientDirectoryClient clients =
                    org.mockito.Mockito.mock(com.fredy.credits_service.client.ClientDirectoryClient.class);
            org.mockito.Mockito.when(clients.findById(1L)).thenReturn(new com.fredy.credits_service.client.ClientInfo(
                    1L, "STANDARD", 1L, LocalDate.of(1990, 5, 17), "PERSONA_NATURAL", "1020304050"));
            com.fredy.credits_service.client.RiskServiceClient risks =
                    org.mockito.Mockito.mock(com.fredy.credits_service.client.RiskServiceClient.class);
            org.mockito.Mockito.when(risks.evaluateStage(org.mockito.ArgumentMatchers.any())).thenReturn(
                    new com.fredy.credits_service.client.StageEvaluationResult(1L, saved.getId(), "APPROVAL", "PASS",
                            java.util.List.of(), 1L, 1, "GR2", 780, "analista", "ANALISTA_RIESGOS", null,
                            java.util.List.of()));
            CreditRequestService withStubs = new CreditRequestService(
                    repository,
                    clients,
                    context.getBean(com.fredy.credits_service.client.OfficeDirectoryClient.class),
                    risks,
                    context.getBean(com.fredy.credits_service.client.PolicyRuleClient.class),
                    calculator,
                    context.getBean(com.fredy.credits_service.service.BankAccountEncryptionService.class),
                    context.getBean(com.fredy.credits_service.repository.CreditDocumentRepository.class),
                    context.getBean(com.fredy.credits_service.service.CreditMetrics.class));
            CreditRequest approved = new org.springframework.transaction.support.TransactionTemplate(
                    context.getBean(org.springframework.transaction.PlatformTransactionManager.class))
                    .execute(status -> withStubs.approve(
                            saved.getId(), "analista", "ANALISTA_RIESGOS", null, null));

            assertEquals(CreditStatus.APPROVED, approved.getStatus());
            assertTrue(approved.getPlanFrozenAt() != null);
            assertEquals(12, approved.getInstallments().size());
            assertEquals(
                    12,
                    repository.findWithInstallmentsById(saved.getId()).orElseThrow()
                            .getInstallments().size());
        }
    }

    @Test
    void liquibaseCreatesCreditDocumentsAndDisbursementColumns() {
        try (ConfigurableApplicationContext context = start(true)) {
            CreditRequestRepository creditRepository = context.getBean(CreditRequestRepository.class);
            CreditDocumentRepository documentRepository = context.getBean(CreditDocumentRepository.class);
            CreditRequest credit = new CreditRequest();
            credit.setClientId(9L);
            credit.setRequestedAmount(new BigDecimal("5000.00"));
            credit.setTermMonths(12);
            credit.setStatus(CreditStatus.DISBURSED);
            credit.setCreatedBy("asesor");
            credit.setDisbursedBy("cajero");
            credit.setDisbursedAt(Instant.parse("2026-10-25T10:00:00Z"));
            credit.setEncryptedDisbursementAccountNumber("encrypted-account");
            credit.setDisbursementAccountLastFour("4321");
            credit.setNetDisbursementAmount(new BigDecimal("4900.00"));
            CreditRequest savedCredit = creditRepository.saveAndFlush(credit);

            CreditDocument document = new CreditDocument();
            document.setId(UUID.randomUUID());
            document.setCreditId(savedCredit.getId());
            document.setType(CreditDocumentType.INCOME_PROOF);
            document.setOriginalFilename("income.pdf");
            document.setMediaType("application/pdf");
            document.setSizeBytes(1024);
            document.setUploadedBy("asesor");
            document.setUploadedAt(Instant.parse("2026-10-25T09:00:00Z"));
            documentRepository.saveAndFlush(document);

            CreditRequest restored = creditRepository.findById(savedCredit.getId()).orElseThrow();
            CreditDocument restoredDocument = documentRepository.findById(document.getId()).orElseThrow();
            assertEquals("cajero", restored.getDisbursedBy());
            assertEquals("4321", restored.getDisbursementAccountLastFour());
            assertEquals(0, new BigDecimal("4900.00").compareTo(restored.getNetDisbursementAmount()));
            assertEquals("income.pdf", restoredDocument.getOriginalFilename());
            assertEquals(savedCredit.getId(), restoredDocument.getCreditId());
        }
    }

    /** Regresión defecto 2: el índice único evita dos filas con la misma Idempotency-Key. */
    @Test
    void idempotencyKeyUniqueIndexRejectsDuplicateRows() {
        try (ConfigurableApplicationContext context = start(true)) {
            CreditRequestRepository repository = context.getBean(CreditRequestRepository.class);

            CreditRequest first = new CreditRequest();
            first.setClientId(1L);
            first.setRequestedAmount(new BigDecimal("1500.00"));
            first.setTermMonths(12);
            first.setStatus(CreditStatus.CREATED);
            first.setCreatedBy("asesor");
            first.setIdempotencyKey("dup-key");
            repository.saveAndFlush(first);

            CreditRequest duplicate = new CreditRequest();
            duplicate.setClientId(1L);
            duplicate.setRequestedAmount(new BigDecimal("1500.00"));
            duplicate.setTermMonths(12);
            duplicate.setStatus(CreditStatus.CREATED);
            duplicate.setCreatedBy("asesor");
            duplicate.setIdempotencyKey("dup-key");

            assertThrows(DataIntegrityViolationException.class, () -> repository.saveAndFlush(duplicate));
            assertEquals(1, repository.findAll().stream()
                    .filter(credit -> "dup-key".equals(credit.getIdempotencyKey()))
                    .count());
        }
    }

    private ConfigurableApplicationContext start(boolean dropFirst) {
        if (!DB_URL.contains("_test")) {
            throw new IllegalStateException("Refusing to run persistence test against a non-test database");
        }
        return new SpringApplicationBuilder(CreditsApplication.class)
                .run(
                        "--server.port=0",
                        "--spring.datasource.url=" + DB_URL,
                        "--spring.datasource.username=" + DB_USER,
                        "--spring.datasource.password=" + DB_PASSWORD,
                        "--spring.liquibase.drop-first=" + dropFirst,
                        "--spring.jpa.hibernate.ddl-auto=validate",
                        "--spring.jpa.show-sql=false",
                        "--app.jwt.secret=test-secret-with-at-least-thirty-two-bytes",
                        "--app.jwt.issuer=auth-service",
                        "--app.internal.token=test-internal-token-with-at-least-thirty-two-bytes");
    }
}
