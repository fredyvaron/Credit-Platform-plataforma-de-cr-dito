package com.fredy.credits_service.service;

import com.fredy.credits_service.client.ClientDirectoryClient;
import com.fredy.credits_service.client.ClientInfo;
import com.fredy.credits_service.client.OfficeDirectoryClient;
import com.fredy.credits_service.client.OfficeInfo;
import com.fredy.credits_service.client.PolicyRuleClient;
import com.fredy.credits_service.client.PolicyRuleSnapshot;
import com.fredy.credits_service.client.RiskEvaluationSnapshot;
import com.fredy.credits_service.client.RiskServiceClient;
import com.fredy.credits_service.dto.CoDebtorRequest;
import com.fredy.credits_service.dto.ComplianceReviewRequest;
import com.fredy.credits_service.dto.CreateCreditRequest;
import com.fredy.credits_service.dto.DisbursementRequest;
import com.fredy.credits_service.entity.AmortizationMethod;
import com.fredy.credits_service.entity.ComplianceDecision;
import com.fredy.credits_service.entity.ComplianceStatus;
import com.fredy.credits_service.entity.CreditInstallment;
import com.fredy.credits_service.entity.CreditRequest;
import com.fredy.credits_service.entity.CreditStatus;
import com.fredy.credits_service.entity.FinancialDecision;
import com.fredy.credits_service.exception.RemoteServiceException;
import com.fredy.credits_service.exception.ResourceNotFoundException;
import com.fredy.credits_service.repository.CreditRequestRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;

@Service
public class CreditRequestService {
    private static final String RISK_MANAGER = "GERENTE_RIESGO";
    private static final String COMPLIANCE_OFFICER = "OFICIAL_CUMPLIMIENTO";
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    private final CreditRequestRepository repository;
    private final ClientDirectoryClient clientDirectory;
    private final OfficeDirectoryClient officeDirectory;
    private final RiskServiceClient riskService;
    private final PolicyRuleClient policyRuleClient;
    private final InstallmentPlanCalculator installmentPlanCalculator;
    private final BankAccountEncryptionService bankAccountEncryptionService;

    public CreditRequestService(
            CreditRequestRepository repository,
            ClientDirectoryClient clientDirectory,
            OfficeDirectoryClient officeDirectory,
            RiskServiceClient riskService,
            PolicyRuleClient policyRuleClient,
            InstallmentPlanCalculator installmentPlanCalculator,
            BankAccountEncryptionService bankAccountEncryptionService) {
        this.repository = repository;
        this.clientDirectory = clientDirectory;
        this.officeDirectory = officeDirectory;
        this.riskService = riskService;
        this.policyRuleClient = policyRuleClient;
        this.installmentPlanCalculator = installmentPlanCalculator;
        this.bankAccountEncryptionService = bankAccountEncryptionService;
    }

    public List<CreditRequest> findAll() { return repository.findAll(); }

    @Transactional(readOnly = true)
    public CreditRequest findDetail(Long id) {
        return repository.findWithInstallmentsById(id)
                .orElseThrow(() -> new IllegalArgumentException("Solicitud no encontrada"));
    }

    public CreditRequest create(CreateCreditRequest request, String createdBy) {
        ClientInfo client = clientDirectory.findById(request.clientId());
        if (client.officeId() == null) {
            throw new IllegalArgumentException("El cliente no tiene una oficina asignada");
        }
        OfficeInfo office = officeDirectory.findById(client.officeId());

        CreditRequest credit = new CreditRequest();
        credit.setClientId(client.id());
        credit.setRequestedAmount(request.requestedAmount());
        credit.setTermMonths(request.termMonths());
        credit.setStatus(CreditStatus.PENDING_RISK);
        credit.setCreatedBy(createdBy);
        credit.setOfficeId(office.id());
        credit.setOfficeCode(office.code());
        credit.setOfficeRiskLevel(office.riskLevel());
        credit.setAmortizationMethod(request.amortizationMethod());
        applyFinancialData(credit, request);
        CreditRequest saved = repository.save(credit);
        try {
            return evaluateAndApplyRisk(saved, client);
        } catch (RemoteServiceException exception) {
            throw new RemoteServiceException(
                    exception.getStatus(),
                    "No se pudo completar la evaluación. La solicitud " + saved.getId()
                            + " permanece en estado PENDING_RISK; reintente con POST /api/credits/"
                            + saved.getId() + "/retry-risk. " + exception.getMessage());
        }
    }

    public CreditRequest retryRiskEvaluation(Long id, String username, String role) {
        CreditRequest credit = findById(id);
        if (credit.getStatus() != CreditStatus.PENDING_RISK) {
            throw new IllegalStateException(
                    "Solo se puede reintentar la evaluación de una solicitud PENDING_RISK");
        }
        if ("ASESOR_COMERCIAL".equals(role)
                && !Objects.equals(credit.getCreatedBy(), username)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Solo el asesor que creó la solicitud puede reintentar la evaluación");
        }
        ClientInfo client = clientDirectory.findById(credit.getClientId());
        return evaluateAndApplyRisk(credit, client);
    }

    @Transactional
    public CreditRequest addCoDebtor(
            Long id, CoDebtorRequest request, String username, String role) {
        CreditRequest credit = findById(id);
        if (credit.getStatus() != CreditStatus.PENDING_CO_DEBTOR) {
            throw new IllegalStateException(
                    "Solo se puede registrar un codeudor cuando la solicitud está PENDING_CO_DEBTOR");
        }
        if ("ASESOR_COMERCIAL".equals(role)
                && !Objects.equals(credit.getCreatedBy(), username)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Solo el asesor que creó la solicitud puede registrar el codeudor");
        }
        applyCoDebtor(credit, request);
        evaluateFinancialCapacity(credit);
        return repository.save(credit);
    }

    @Transactional
    public CreditRequest reviewCompliance(
            Long id, ComplianceReviewRequest request, String username, String role) {
        if (!COMPLIANCE_OFFICER.equals(role)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Solo OFICIAL_CUMPLIMIENTO puede emitir el dictamen");
        }
        CreditRequest credit = findById(id);
        if (credit.getStatus() != CreditStatus.UNDER_COMPLIANCE_REVIEW
                || credit.getComplianceStatus() != ComplianceStatus.PENDING) {
            throw new IllegalStateException(
                    "La solicitud no está pendiente de revisión de cumplimiento");
        }
        if (request.decision() == ComplianceDecision.REJECTED
                && (request.notes() == null || request.notes().isBlank())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El rechazo de cumplimiento requiere un motivo");
        }

        credit.setComplianceReviewedBy(username);
        credit.setComplianceReviewedAt(Instant.now());
        credit.setComplianceNotes(request.notes() == null ? null : request.notes().trim());
        if (request.decision() == ComplianceDecision.APPROVED) {
            credit.setComplianceStatus(ComplianceStatus.APPROVED);
            credit.setStatus(CreditStatus.UNDER_RISK_REVIEW);
        } else {
            credit.setComplianceStatus(ComplianceStatus.REJECTED);
            credit.setStatus(CreditStatus.REJECTED);
        }
        return repository.save(credit);
    }

    @Transactional
    public CreditRequest approve(
            Long id,
            String username,
            String role,
            String officeCode,
            String reason) {
        CreditRequest credit = findById(id);

        if (credit.getRiskScore() == null) {
            throw new IllegalStateException("La solicitud no tiene evaluación de riesgo");
        }
        if ("REJECTED".equals(credit.getRiskResult())) {
            throw new IllegalStateException("La solicitud fue rechazada por riesgo");
        }
        if (credit.getStatus() != CreditStatus.UNDER_RISK_REVIEW) {
            throw new IllegalStateException("La solicitud no puede aprobarse en su estado actual");
        }
        if (credit.getFinancialDecision() != FinancialDecision.PASS) {
            throw new IllegalStateException(
                    "La solicitud no tiene una evaluación de capacidad de pago aprobada");
        }
        if (credit.isComplianceRequired()
                && credit.getComplianceStatus() != ComplianceStatus.APPROVED) {
            throw new IllegalStateException(
                    "La solicitud requiere un dictamen favorable de cumplimiento");
        }
        if (credit.getRequiredApprovalRole() == null) {
            throw new IllegalStateException("La solicitud no tiene una regla de aprobación resuelta");
        }
        if (role == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "El token no contiene un rol");
        }

        boolean override = !credit.getRequiredApprovalRole().equals(role);
        if (override && !RISK_MANAGER.equals(role)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "La solicitud requiere el rol " + credit.getRequiredApprovalRole());
        }
        if (credit.isApprovalOfficeScoped()
                && !Objects.equals(credit.getOfficeCode(), officeCode)
                && !override) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "La solicitud requiere aprobación de la oficina " + credit.getOfficeCode());
        }
        if (override && (reason == null || reason.isBlank())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La anulación de la regla requiere un motivo");
        }

        ensureFinancialTerms(credit);
        Instant approvedAt = Instant.now();
        LocalDate baseDate = approvedAt.atZone(ZoneOffset.UTC).toLocalDate();
        applyFinancialPlan(
                credit,
                credit.getAnnualInterestRate(),
                credit.getAmortizationMethod(),
                baseDate,
                approvedAt);
        credit.setStatus(CreditStatus.APPROVED);
        credit.setApprovedBy(username);
        credit.setOverrideApplied(override);
        credit.setApprovalReason(override ? reason.trim() : null);
        credit.setApprovedAt(approvedAt);
        return repository.save(credit);
    }

    @Transactional
    public CreditRequest reject(
            Long id,
            String username,
            String role,
            String officeCode,
            String reason) {
        CreditRequest credit = findById(id);
        validateOfficeScope(credit, role, officeCode);
        if (credit.getStatus() == CreditStatus.DISBURSED) {
            throw new IllegalStateException("No se puede rechazar una solicitud desembolsada");
        }
        if (credit.getStatus() == CreditStatus.REJECTED) {
            throw new IllegalStateException("La solicitud ya fue rechazada");
        }
        if (credit.getStatus() == CreditStatus.APPROVED && !RISK_MANAGER.equals(role)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Solo GERENTE_RIESGO puede rechazar una solicitud aprobada");
        }
        if (reason == null || reason.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El motivo de rechazo es obligatorio");
        }
        credit.setStatus(CreditStatus.REJECTED);
        credit.setRejectedBy(username);
        credit.setRejectedAt(Instant.now());
        credit.setRejectionReason(reason.trim());
        return repository.save(credit);
    }

    @Transactional
    public CreditRequest disburse(
            Long id,
            DisbursementRequest request,
            String username,
            String role,
            String officeCode) {
        CreditRequest credit = findById(id);
        validateOfficeScope(credit, role, officeCode);
        if (credit.getStatus() != CreditStatus.APPROVED) {
            throw new IllegalStateException("Solo se puede desembolsar una solicitud aprobada");
        }
        if (request != null) {
            credit.setDisbursementBankName(trimToNull(request.bankName()));
            credit.setDisbursementAccountType(request.accountType());
            String accountNumber = trimToNull(request.accountNumber());
            if (accountNumber != null) {
                credit.setEncryptedDisbursementAccountNumber(
                        bankAccountEncryptionService.encrypt(accountNumber));
                credit.setDisbursementAccountLastFour(
                        accountNumber.substring(accountNumber.length() - 4));
            }
            credit.setDisbursementReference(trimToNull(request.transactionReference()));
            credit.setNetDisbursementAmount(request.netAmount());
        }
        credit.setStatus(CreditStatus.DISBURSED);
        credit.setDisbursedBy(username);
        credit.setDisbursedAt(Instant.now());
        return repository.save(credit);
    }

    private CreditRequest evaluateAndApplyRisk(CreditRequest credit, ClientInfo client) {
        RiskEvaluationSnapshot evaluation = riskService.evaluate(
                credit.getId(),
                client.segment(),
                credit.getRequestedAmount(),
                credit.getTermMonths());

        credit.setRiskScore(evaluation.score());
        credit.setRiskResult(evaluation.result());
        credit.setRiskEvaluationId(evaluation.id());
        credit.setClientRiskLevel(evaluation.riskLevel());

        if ("REJECTED".equals(evaluation.result())) {
            credit.setStatus(CreditStatus.REJECTED);
            return repository.save(credit);
        }

        PolicyRuleSnapshot rule = policyRuleClient.resolve(
                credit.getRequestedAmount(),
                credit.getOfficeCode(),
                credit.getOfficeRiskLevel(),
                evaluation.riskLevel());
        credit.setRequiredApprovalRole(rule.requiredRole());
        credit.setApprovalOfficeScoped(rule.officeScoped());
        applyPolicyFinancialLimits(credit, rule);
        AmortizationMethod method = credit.getAmortizationMethod() == null
                ? rule.amortizationMethod()
                : credit.getAmortizationMethod();
        if (method == null || rule.annualInterestRate() == null) {
            throw new IllegalStateException(
                    "La política activa no tiene método de amortización o tasa configurados");
        }
        applyFinancialPlan(
                credit,
                rule.annualInterestRate(),
                method,
                LocalDate.now(ZoneOffset.UTC),
                null);
        evaluateFinancialCapacity(credit);
        return repository.save(credit);
    }

    private void applyFinancialData(CreditRequest credit, CreateCreditRequest request) {
        if (request.monthlyIncome() == null || request.monthlyIncome().signum() <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El ingreso mensual del solicitante es obligatorio");
        }
        credit.setMonthlyIncome(request.monthlyIncome());
        credit.setOtherMonthlyObligations(
                request.otherMonthlyObligations() == null
                        ? BigDecimal.ZERO
                        : request.otherMonthlyObligations());
        credit.setIncomeProofReference(trimToNull(request.incomeProofReference()));
        credit.setApplicantPep(request.pep());
        credit.setApplicantForeignTaxResident(request.foreignTaxResident());
        if (request.coDebtor() != null) {
            applyCoDebtor(credit, request.coDebtor());
        }
    }

    private void applyCoDebtor(CreditRequest credit, CoDebtorRequest coDebtor) {
        if (!coDebtor.consent()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El codeudor debe autorizar expresamente su evaluación");
        }
        if (coDebtor.monthlyIncome() == null || coDebtor.monthlyIncome().signum() <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El ingreso mensual del codeudor es obligatorio");
        }
        credit.setCoDebtorUsed(true);
        credit.setCoDebtorFullName(coDebtor.fullName());
        credit.setCoDebtorDocumentNumber(coDebtor.documentNumber());
        credit.setCoDebtorMonthlyIncome(coDebtor.monthlyIncome());
        credit.setCoDebtorOtherMonthlyObligations(
                coDebtor.otherMonthlyObligations() == null
                        ? BigDecimal.ZERO
                        : coDebtor.otherMonthlyObligations());
        credit.setCoDebtorIncomeProofReference(trimToNull(coDebtor.incomeProofReference()));
        credit.setCoDebtorConsent(true);
        credit.setCoDebtorPep(coDebtor.pep());
        credit.setCoDebtorForeignTaxResident(coDebtor.foreignTaxResident());
    }

    private void applyPolicyFinancialLimits(CreditRequest credit, PolicyRuleSnapshot rule) {
        if (rule.minimumMonthlyIncome() == null
                || rule.maxPaymentToIncomeRatio() == null
                || rule.maxDebtToIncomeRatio() == null) {
            throw new IllegalStateException(
                    "La política activa no tiene umbrales financieros configurados");
        }
        credit.setPolicyMinimumMonthlyIncome(rule.minimumMonthlyIncome());
        credit.setPolicyMaxPaymentToIncomeRatio(rule.maxPaymentToIncomeRatio());
        credit.setPolicyMaxDebtToIncomeRatio(rule.maxDebtToIncomeRatio());
        credit.setPolicyRequireCodebtorBelowMinimumIncome(
                rule.requireCodebtorBelowMinimumIncome());
    }

    private FinancialDecision evaluateFinancialDecision(CreditRequest credit) {
        if (credit.getMonthlyIncome() == null || credit.getMonthlyIncome().signum() <= 0) {
            throw new IllegalStateException(
                    "La solicitud no tiene ingreso mensual para evaluar capacidad de pago");
        }
        BigDecimal payment = credit.getInstallments().stream()
                .map(CreditInstallment::getTotal)
                .filter(Objects::nonNull)
                .max(BigDecimal::compareTo)
                .orElseThrow(() -> new IllegalStateException(
                        "La solicitud no tiene plan de pagos para evaluar capacidad"));

        BigDecimal totalIncome = credit.getMonthlyIncome();
        BigDecimal totalObligations = nonNull(credit.getOtherMonthlyObligations());
        if (credit.isCoDebtorUsed()) {
            totalIncome = totalIncome.add(nonNull(credit.getCoDebtorMonthlyIncome()));
            totalObligations = totalObligations.add(
                    nonNull(credit.getCoDebtorOtherMonthlyObligations()));
        }
        BigDecimal rci = percentage(payment, totalIncome);
        BigDecimal dti = percentage(payment.add(totalObligations), totalIncome);
        credit.setMonthlyPayment(payment);
        credit.setPaymentToIncomeRatio(rci);
        credit.setDebtToIncomeRatio(dti);

        boolean belowMinimum = credit.isPolicyRequireCodebtorBelowMinimumIncome()
                && totalIncome.compareTo(credit.getPolicyMinimumMonthlyIncome()) < 0;
        boolean exceedsRci = rci.compareTo(credit.getPolicyMaxPaymentToIncomeRatio()) > 0;
        boolean exceedsDti = dti.compareTo(credit.getPolicyMaxDebtToIncomeRatio()) > 0;
        boolean insufficient = belowMinimum || exceedsRci || exceedsDti;

        if (insufficient && !credit.isCoDebtorUsed()) {
            credit.setFinancialDecision(FinancialDecision.CO_DEBTOR_REQUIRED);
            credit.setFinancialEvaluationReason(
                    "Capacidad de pago insuficiente con el solicitante; se requiere codeudor "
                            + "(RCI " + rci.toPlainString() + "%, DTI "
                            + dti.toPlainString() + "%).");
            return FinancialDecision.CO_DEBTOR_REQUIRED;
        }
        if (insufficient) {
            credit.setFinancialDecision(FinancialDecision.FAILED);
            credit.setFinancialEvaluationReason(
                    "Capacidad de pago insuficiente incluso con codeudor "
                            + "(RCI " + rci.toPlainString() + "%, DTI "
                            + dti.toPlainString() + "%).");
            return FinancialDecision.FAILED;
        }

        credit.setFinancialDecision(FinancialDecision.PASS);
        credit.setFinancialEvaluationReason(
                "Capacidad de pago viable"
                        + (credit.isCoDebtorUsed() ? " con codeudor" : "")
                        + " (RCI " + rci.toPlainString() + "%, DTI "
                        + dti.toPlainString() + "%).");
        return FinancialDecision.PASS;
    }

    @Transactional
    private void evaluateFinancialCapacity(CreditRequest credit) {
        FinancialDecision decision = evaluateFinancialDecision(credit);
        if (decision == FinancialDecision.CO_DEBTOR_REQUIRED) {
            credit.setStatus(CreditStatus.PENDING_CO_DEBTOR);
            credit.setComplianceRequired(false);
            credit.setComplianceStatus(ComplianceStatus.NOT_REQUIRED);
        } else if (decision == FinancialDecision.FAILED) {
            credit.setStatus(CreditStatus.REJECTED);
            credit.setComplianceRequired(false);
            credit.setComplianceStatus(ComplianceStatus.NOT_REQUIRED);
        } else {
            boolean complianceRequired = credit.isApplicantPep()
                    || credit.isApplicantForeignTaxResident()
                    || credit.isCoDebtorPep()
                    || credit.isCoDebtorForeignTaxResident();
            credit.setComplianceRequired(complianceRequired);
            credit.setComplianceStatus(
                    complianceRequired ? ComplianceStatus.PENDING : ComplianceStatus.NOT_REQUIRED);
            credit.setComplianceReviewedBy(null);
            credit.setComplianceReviewedAt(null);
            credit.setComplianceNotes(null);
            credit.setStatus(complianceRequired
                    ? CreditStatus.UNDER_COMPLIANCE_REVIEW
                    : CreditStatus.UNDER_RISK_REVIEW);
        }
    }

    private BigDecimal percentage(BigDecimal value, BigDecimal base) {
        return value.multiply(ONE_HUNDRED).divide(base, 2, RoundingMode.HALF_UP);
    }

    private BigDecimal nonNull(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private void ensureFinancialTerms(CreditRequest credit) {
        if (credit.getAnnualInterestRate() != null && credit.getAmortizationMethod() != null) {
            return;
        }
        PolicyRuleSnapshot terms = policyRuleClient.resolve(
                credit.getRequestedAmount(),
                credit.getOfficeCode(),
                credit.getOfficeRiskLevel(),
                credit.getClientRiskLevel());
        if (credit.getAmortizationMethod() == null) {
            credit.setAmortizationMethod(terms.amortizationMethod());
        }
        if (credit.getAnnualInterestRate() == null) {
            credit.setAnnualInterestRate(terms.annualInterestRate());
        }
        if (credit.getAmortizationMethod() == null || credit.getAnnualInterestRate() == null) {
            throw new IllegalStateException(
                    "La política activa no tiene método de amortización o tasa configurados");
        }
    }

    private void applyFinancialPlan(
            CreditRequest credit,
            BigDecimal annualInterestRate,
            AmortizationMethod method,
            LocalDate baseDate,
            Instant frozenAt) {
        InstallmentPlan plan = installmentPlanCalculator.calculate(
                credit.getRequestedAmount(),
                credit.getTermMonths(),
                annualInterestRate,
                method,
                baseDate);
        credit.clearInstallments();
        repository.flush();
        for (InstallmentPlan.PlannedInstallment planned : plan.installments()) {
            CreditInstallment installment = new CreditInstallment();
            installment.setInstallmentNumber(planned.installmentNumber());
            installment.setDueDate(planned.dueDate());
            installment.setOpeningBalance(planned.openingBalance());
            installment.setPrincipal(planned.principal());
            installment.setInterest(planned.interest());
            installment.setTotal(planned.total());
            installment.setClosingBalance(planned.closingBalance());
            credit.addInstallment(installment);
        }
        credit.setAmortizationMethod(method);
        credit.setAnnualInterestRate(annualInterestRate);
        credit.setTotalInterest(plan.totalInterest());
        credit.setTotalPayable(plan.totalPayable());
        credit.setFirstDueDate(plan.firstDueDate());
        credit.setFinalDueDate(plan.finalDueDate());
        credit.setPlanFrozenAt(frozenAt);
    }

    private CreditRequest findById(Long id) {
        return repository.findWithInstallmentsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Solicitud no encontrada"));
    }

    private void validateOfficeScope(CreditRequest credit, String role, String officeCode) {
        if (credit.getOfficeCode() == null
                || officeCode == null
                || RISK_MANAGER.equals(role)
                || "ANALISTA_RIESGOS".equals(role)
                || "ANALISTA_CREDITO".equals(role)) {
            return;
        }
        if (!Objects.equals(credit.getOfficeCode(), officeCode)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "La operación solo está permitida en la oficina " + credit.getOfficeCode());
        }
    }
}
