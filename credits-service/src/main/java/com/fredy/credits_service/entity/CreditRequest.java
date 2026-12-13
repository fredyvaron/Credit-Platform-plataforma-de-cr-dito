package com.fredy.credits_service.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "credit_requests")
public class CreditRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long clientId;
    @Column(precision = 19, scale = 2)
    private BigDecimal requestedAmount;
    private Integer termMonths;
    @Enumerated(EnumType.STRING)
    private CreditStatus status;
    private String createdBy;
    private Integer riskScore;
    private String riskResult;
    private Long riskEvaluationId;
    private String clientRiskLevel;
    private Long officeId;
    @Column(length = 50)
    private String officeCode;
    @Column(length = 20)
    private String officeRiskLevel;
    @Column(length = 50)
    private String requiredApprovalRole;
    private boolean approvalOfficeScoped;
    private String approvedBy;
    @Column(length = 500)
    private String approvalReason;
    private boolean overrideApplied;
    private Instant approvedAt;
    @Column(length = 255)
    private String rejectedBy;
    private Instant rejectedAt;
    @Column(length = 1000)
    private String rejectionReason;
    @Column(name = "risk_attempt", nullable = false)
    private Integer riskAttempt = 1;
    @Column(name = "risk_return_reason", length = 1000)
    private String riskReturnReason;
    @Column(name = "idempotency_key", length = 120)
    private String idempotencyKey;
    @Column(name = "risk_group", length = 10)
    private String riskGroup;
    @Column(name = "correction_reason", length = 1000)
    private String correctionReason;
    @Column(name = "corrected_by")
    private String correctedBy;
    @Column(name = "corrected_at")
    private java.time.Instant correctedAt;
    @Column(length = 255)
    private String disbursedBy;
    private Instant disbursedAt;
    @Column(length = 120)
    private String disbursementBankName;
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private BankAccountType disbursementAccountType;
    @Column(length = 1024)
    private String encryptedDisbursementAccountNumber;
    @Column(length = 4)
    private String disbursementAccountLastFour;
    @Column(length = 255)
    private String disbursementReference;
    @Column(precision = 19, scale = 2)
    private BigDecimal netDisbursementAmount;
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private AmortizationMethod amortizationMethod;
    @Column(precision = 7, scale = 4)
    private BigDecimal annualInterestRate;
    @Column(precision = 19, scale = 2)
    private BigDecimal totalInterest;
    @Column(precision = 19, scale = 2)
    private BigDecimal totalPayable;
    private LocalDate firstDueDate;
    private LocalDate finalDueDate;
    private Instant planFrozenAt;
    @Column(precision = 19, scale = 2)
    private BigDecimal monthlyIncome;
    @Column(precision = 19, scale = 2)
    private BigDecimal otherMonthlyObligations = BigDecimal.ZERO;
    @Column(length = 255)
    private String incomeProofReference;
    private boolean applicantPep;
    private boolean applicantForeignTaxResident;
    private boolean coDebtorUsed;
    @Column(length = 150)
    private String coDebtorFullName;
    @Column(length = 50)
    private String coDebtorDocumentNumber;
    @Column(precision = 19, scale = 2)
    private BigDecimal coDebtorMonthlyIncome;
    @Column(precision = 19, scale = 2)
    private BigDecimal coDebtorOtherMonthlyObligations = BigDecimal.ZERO;
    @Column(length = 255)
    private String coDebtorIncomeProofReference;
    private boolean coDebtorConsent;
    private boolean coDebtorPep;
    private boolean coDebtorForeignTaxResident;
    @Column(precision = 19, scale = 2)
    private BigDecimal monthlyPayment;
    @Column(precision = 7, scale = 2)
    private BigDecimal paymentToIncomeRatio;
    @Column(precision = 7, scale = 2)
    private BigDecimal debtToIncomeRatio;
    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private FinancialDecision financialDecision;
    @Column(length = 1000)
    private String financialEvaluationReason;
    @Column(precision = 19, scale = 2)
    private BigDecimal policyMinimumMonthlyIncome;
    @Column(precision = 7, scale = 2)
    private BigDecimal policyMaxPaymentToIncomeRatio;
    @Column(precision = 7, scale = 2)
    private BigDecimal policyMaxDebtToIncomeRatio;
    private boolean policyRequireCodebtorBelowMinimumIncome;
    private boolean complianceRequired;
    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private ComplianceStatus complianceStatus = ComplianceStatus.NOT_REQUIRED;
    @Column(length = 100)
    private String complianceReviewedBy;
    private Instant complianceReviewedAt;
    @Column(length = 1000)
    private String complianceNotes;
    @OneToMany(mappedBy = "creditRequest", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("installmentNumber ASC")
    private List<CreditInstallment> installments = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getClientId() { return clientId; }
    public void setClientId(Long clientId) { this.clientId = clientId; }
    public BigDecimal getRequestedAmount() { return requestedAmount; }
    public void setRequestedAmount(BigDecimal requestedAmount) { this.requestedAmount = requestedAmount; }
    public Integer getTermMonths() { return termMonths; }
    public void setTermMonths(Integer termMonths) { this.termMonths = termMonths; }
    public CreditStatus getStatus() { return status; }
    public void setStatus(CreditStatus status) { this.status = status; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public Integer getRiskScore() { return riskScore; }
    public void setRiskScore(Integer riskScore) { this.riskScore = riskScore; }
    public String getRiskResult() { return riskResult; }
    public void setRiskResult(String riskResult) { this.riskResult = riskResult; }
    public Long getRiskEvaluationId() { return riskEvaluationId; }
    public void setRiskEvaluationId(Long riskEvaluationId) { this.riskEvaluationId = riskEvaluationId; }
    public String getClientRiskLevel() { return clientRiskLevel; }
    public void setClientRiskLevel(String clientRiskLevel) { this.clientRiskLevel = clientRiskLevel; }
    public Long getOfficeId() { return officeId; }
    public void setOfficeId(Long officeId) { this.officeId = officeId; }
    public String getOfficeCode() { return officeCode; }
    public void setOfficeCode(String officeCode) { this.officeCode = officeCode; }
    public String getOfficeRiskLevel() { return officeRiskLevel; }
    public void setOfficeRiskLevel(String officeRiskLevel) { this.officeRiskLevel = officeRiskLevel; }
    public String getRequiredApprovalRole() { return requiredApprovalRole; }
    public void setRequiredApprovalRole(String requiredApprovalRole) { this.requiredApprovalRole = requiredApprovalRole; }
    public boolean isApprovalOfficeScoped() { return approvalOfficeScoped; }
    public void setApprovalOfficeScoped(boolean approvalOfficeScoped) { this.approvalOfficeScoped = approvalOfficeScoped; }
    public String getApprovedBy() { return approvedBy; }
    public void setApprovedBy(String approvedBy) { this.approvedBy = approvedBy; }
    public String getApprovalReason() { return approvalReason; }
    public void setApprovalReason(String approvalReason) { this.approvalReason = approvalReason; }
    public boolean isOverrideApplied() { return overrideApplied; }
    public void setOverrideApplied(boolean overrideApplied) { this.overrideApplied = overrideApplied; }
    public Instant getApprovedAt() { return approvedAt; }
    public void setApprovedAt(Instant approvedAt) { this.approvedAt = approvedAt; }
    public String getRejectedBy() { return rejectedBy; }
    public void setRejectedBy(String rejectedBy) { this.rejectedBy = rejectedBy; }
    public Instant getRejectedAt() { return rejectedAt; }
    public void setRejectedAt(Instant rejectedAt) { this.rejectedAt = rejectedAt; }
    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; }
    public Integer getRiskAttempt() { return riskAttempt; }
    public void setRiskAttempt(Integer riskAttempt) { this.riskAttempt = riskAttempt; }
    public String getRiskGroup() { return riskGroup; }
    public void setRiskGroup(String riskGroup) { this.riskGroup = riskGroup; }
    public String getRiskReturnReason() { return riskReturnReason; }
    public void setRiskReturnReason(String riskReturnReason) { this.riskReturnReason = riskReturnReason; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
    public String getCorrectionReason() { return correctionReason; }
    public void setCorrectionReason(String correctionReason) { this.correctionReason = correctionReason; }
    public String getCorrectedBy() { return correctedBy; }
    public void setCorrectedBy(String correctedBy) { this.correctedBy = correctedBy; }
    public java.time.Instant getCorrectedAt() { return correctedAt; }
    public void setCorrectedAt(java.time.Instant correctedAt) { this.correctedAt = correctedAt; }
    public String getDisbursedBy() { return disbursedBy; }
    public void setDisbursedBy(String disbursedBy) { this.disbursedBy = disbursedBy; }
    public Instant getDisbursedAt() { return disbursedAt; }
    public void setDisbursedAt(Instant disbursedAt) { this.disbursedAt = disbursedAt; }
    public String getDisbursementBankName() { return disbursementBankName; }
    public void setDisbursementBankName(String disbursementBankName) {
        this.disbursementBankName = disbursementBankName;
    }
    public BankAccountType getDisbursementAccountType() { return disbursementAccountType; }
    public void setDisbursementAccountType(BankAccountType disbursementAccountType) {
        this.disbursementAccountType = disbursementAccountType;
    }
    public String getEncryptedDisbursementAccountNumber() {
        return encryptedDisbursementAccountNumber;
    }
    public void setEncryptedDisbursementAccountNumber(String encryptedDisbursementAccountNumber) {
        this.encryptedDisbursementAccountNumber = encryptedDisbursementAccountNumber;
    }
    public String getDisbursementAccountLastFour() { return disbursementAccountLastFour; }
    public void setDisbursementAccountLastFour(String disbursementAccountLastFour) {
        this.disbursementAccountLastFour = disbursementAccountLastFour;
    }
    public String getDisbursementReference() { return disbursementReference; }
    public void setDisbursementReference(String disbursementReference) {
        this.disbursementReference = disbursementReference;
    }
    public BigDecimal getNetDisbursementAmount() { return netDisbursementAmount; }
    public void setNetDisbursementAmount(BigDecimal netDisbursementAmount) {
        this.netDisbursementAmount = netDisbursementAmount;
    }
    public String getMaskedDisbursementAccountNumber() {
        return disbursementAccountLastFour == null ? null : "**** " + disbursementAccountLastFour;
    }
    public AmortizationMethod getAmortizationMethod() { return amortizationMethod; }
    public void setAmortizationMethod(AmortizationMethod amortizationMethod) {
        this.amortizationMethod = amortizationMethod;
    }
    public BigDecimal getAnnualInterestRate() { return annualInterestRate; }
    public void setAnnualInterestRate(BigDecimal annualInterestRate) {
        this.annualInterestRate = annualInterestRate;
    }
    public BigDecimal getTotalInterest() { return totalInterest; }
    public void setTotalInterest(BigDecimal totalInterest) { this.totalInterest = totalInterest; }
    public BigDecimal getTotalPayable() { return totalPayable; }
    public void setTotalPayable(BigDecimal totalPayable) { this.totalPayable = totalPayable; }
    public LocalDate getFirstDueDate() { return firstDueDate; }
    public void setFirstDueDate(LocalDate firstDueDate) { this.firstDueDate = firstDueDate; }
    public LocalDate getFinalDueDate() { return finalDueDate; }
    public void setFinalDueDate(LocalDate finalDueDate) { this.finalDueDate = finalDueDate; }
    public Instant getPlanFrozenAt() { return planFrozenAt; }
    public void setPlanFrozenAt(Instant planFrozenAt) { this.planFrozenAt = planFrozenAt; }
    public BigDecimal getMonthlyIncome() { return monthlyIncome; }
    public void setMonthlyIncome(BigDecimal monthlyIncome) { this.monthlyIncome = monthlyIncome; }
    public BigDecimal getOtherMonthlyObligations() { return otherMonthlyObligations; }
    public void setOtherMonthlyObligations(BigDecimal otherMonthlyObligations) {
        this.otherMonthlyObligations = otherMonthlyObligations;
    }
    public String getIncomeProofReference() { return incomeProofReference; }
    public void setIncomeProofReference(String incomeProofReference) {
        this.incomeProofReference = incomeProofReference;
    }
    public boolean isApplicantPep() { return applicantPep; }
    public void setApplicantPep(boolean applicantPep) { this.applicantPep = applicantPep; }
    public boolean isApplicantForeignTaxResident() { return applicantForeignTaxResident; }
    public void setApplicantForeignTaxResident(boolean applicantForeignTaxResident) {
        this.applicantForeignTaxResident = applicantForeignTaxResident;
    }
    public boolean isCoDebtorUsed() { return coDebtorUsed; }
    public void setCoDebtorUsed(boolean coDebtorUsed) { this.coDebtorUsed = coDebtorUsed; }
    public String getCoDebtorFullName() { return coDebtorFullName; }
    public void setCoDebtorFullName(String coDebtorFullName) { this.coDebtorFullName = coDebtorFullName; }
    public String getCoDebtorDocumentNumber() { return coDebtorDocumentNumber; }
    public void setCoDebtorDocumentNumber(String coDebtorDocumentNumber) {
        this.coDebtorDocumentNumber = coDebtorDocumentNumber;
    }
    public BigDecimal getCoDebtorMonthlyIncome() { return coDebtorMonthlyIncome; }
    public void setCoDebtorMonthlyIncome(BigDecimal coDebtorMonthlyIncome) {
        this.coDebtorMonthlyIncome = coDebtorMonthlyIncome;
    }
    public BigDecimal getCoDebtorOtherMonthlyObligations() { return coDebtorOtherMonthlyObligations; }
    public void setCoDebtorOtherMonthlyObligations(BigDecimal coDebtorOtherMonthlyObligations) {
        this.coDebtorOtherMonthlyObligations = coDebtorOtherMonthlyObligations;
    }
    public String getCoDebtorIncomeProofReference() { return coDebtorIncomeProofReference; }
    public void setCoDebtorIncomeProofReference(String coDebtorIncomeProofReference) {
        this.coDebtorIncomeProofReference = coDebtorIncomeProofReference;
    }
    public boolean isCoDebtorConsent() { return coDebtorConsent; }
    public void setCoDebtorConsent(boolean coDebtorConsent) { this.coDebtorConsent = coDebtorConsent; }
    public boolean isCoDebtorPep() { return coDebtorPep; }
    public void setCoDebtorPep(boolean coDebtorPep) { this.coDebtorPep = coDebtorPep; }
    public boolean isCoDebtorForeignTaxResident() { return coDebtorForeignTaxResident; }
    public void setCoDebtorForeignTaxResident(boolean coDebtorForeignTaxResident) {
        this.coDebtorForeignTaxResident = coDebtorForeignTaxResident;
    }
    public BigDecimal getMonthlyPayment() { return monthlyPayment; }
    public void setMonthlyPayment(BigDecimal monthlyPayment) { this.monthlyPayment = monthlyPayment; }
    public BigDecimal getPaymentToIncomeRatio() { return paymentToIncomeRatio; }
    public void setPaymentToIncomeRatio(BigDecimal paymentToIncomeRatio) {
        this.paymentToIncomeRatio = paymentToIncomeRatio;
    }
    public BigDecimal getDebtToIncomeRatio() { return debtToIncomeRatio; }
    public void setDebtToIncomeRatio(BigDecimal debtToIncomeRatio) {
        this.debtToIncomeRatio = debtToIncomeRatio;
    }
    public FinancialDecision getFinancialDecision() { return financialDecision; }
    public void setFinancialDecision(FinancialDecision financialDecision) {
        this.financialDecision = financialDecision;
    }
    public String getFinancialEvaluationReason() { return financialEvaluationReason; }
    public void setFinancialEvaluationReason(String financialEvaluationReason) {
        this.financialEvaluationReason = financialEvaluationReason;
    }
    public BigDecimal getPolicyMinimumMonthlyIncome() { return policyMinimumMonthlyIncome; }
    public void setPolicyMinimumMonthlyIncome(BigDecimal policyMinimumMonthlyIncome) {
        this.policyMinimumMonthlyIncome = policyMinimumMonthlyIncome;
    }
    public BigDecimal getPolicyMaxPaymentToIncomeRatio() { return policyMaxPaymentToIncomeRatio; }
    public void setPolicyMaxPaymentToIncomeRatio(BigDecimal policyMaxPaymentToIncomeRatio) {
        this.policyMaxPaymentToIncomeRatio = policyMaxPaymentToIncomeRatio;
    }
    public BigDecimal getPolicyMaxDebtToIncomeRatio() { return policyMaxDebtToIncomeRatio; }
    public void setPolicyMaxDebtToIncomeRatio(BigDecimal policyMaxDebtToIncomeRatio) {
        this.policyMaxDebtToIncomeRatio = policyMaxDebtToIncomeRatio;
    }
    public boolean isPolicyRequireCodebtorBelowMinimumIncome() {
        return policyRequireCodebtorBelowMinimumIncome;
    }
    public void setPolicyRequireCodebtorBelowMinimumIncome(
            boolean policyRequireCodebtorBelowMinimumIncome) {
        this.policyRequireCodebtorBelowMinimumIncome = policyRequireCodebtorBelowMinimumIncome;
    }
    public boolean isComplianceRequired() { return complianceRequired; }
    public void setComplianceRequired(boolean complianceRequired) {
        this.complianceRequired = complianceRequired;
    }
    public ComplianceStatus getComplianceStatus() { return complianceStatus; }
    public void setComplianceStatus(ComplianceStatus complianceStatus) {
        this.complianceStatus = complianceStatus;
    }
    public String getComplianceReviewedBy() { return complianceReviewedBy; }
    public void setComplianceReviewedBy(String complianceReviewedBy) {
        this.complianceReviewedBy = complianceReviewedBy;
    }
    public Instant getComplianceReviewedAt() { return complianceReviewedAt; }
    public void setComplianceReviewedAt(Instant complianceReviewedAt) {
        this.complianceReviewedAt = complianceReviewedAt;
    }
    public String getComplianceNotes() { return complianceNotes; }
    public void setComplianceNotes(String complianceNotes) { this.complianceNotes = complianceNotes; }
    public List<CreditInstallment> getInstallments() { return installments; }
    public void setInstallments(List<CreditInstallment> installments) {
        this.installments = installments;
    }
    public void clearInstallments() {
        installments.clear();
    }
    public void addInstallment(CreditInstallment installment) {
        installment.setCreditRequest(this);
        installments.add(installment);
    }
}
