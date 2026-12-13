package com.fredy.credits_service.dto;

import com.fredy.credits_service.entity.AmortizationMethod;
import com.fredy.credits_service.entity.ComplianceStatus;
import com.fredy.credits_service.entity.CreditRequest;
import com.fredy.credits_service.entity.CreditStatus;
import com.fredy.credits_service.entity.FinancialDecision;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record CreditResponse(
        Long id,
        Long clientId,
        BigDecimal requestedAmount,
        Integer termMonths,
        CreditStatus status,
        String createdBy,
        Integer riskScore,
        String riskResult,
        String clientRiskLevel,
        Long riskEvaluationId,
        Long officeId,
        String officeCode,
        String officeRiskLevel,
        String requiredApprovalRole,
        boolean approvalOfficeScoped,
        String approvedBy,
        String approvalReason,
        boolean overrideApplied,
        Instant approvedAt,
        String rejectedBy,
        Instant rejectedAt,
        String rejectionReason,
        Integer riskAttempt,
        String riskReturnReason,
        String riskGroup,
        AmortizationMethod amortizationMethod,
        BigDecimal annualInterestRate,
        BigDecimal totalInterest,
        BigDecimal totalPayable,
        LocalDate firstDueDate,
        LocalDate finalDueDate,
        Instant planFrozenAt,
        BigDecimal monthlyIncome,
        BigDecimal otherMonthlyObligations,
        String incomeProofReference,
        boolean applicantPep,
        boolean applicantForeignTaxResident,
        CoDebtorResponse coDebtor,
        BigDecimal monthlyPayment,
        BigDecimal paymentToIncomeRatio,
        BigDecimal debtToIncomeRatio,
        FinancialDecision financialDecision,
        String financialEvaluationReason,
        BigDecimal policyMinimumMonthlyIncome,
        BigDecimal policyMaxPaymentToIncomeRatio,
        BigDecimal policyMaxDebtToIncomeRatio,
        boolean policyRequireCodebtorBelowMinimumIncome,
        boolean complianceRequired,
        ComplianceStatus complianceStatus,
        String complianceReviewedBy,
        Instant complianceReviewedAt,
        String complianceNotes,
        List<InstallmentResponse> installments,
        String disbursedBy,
        Instant disbursedAt,
        String disbursementBankName,
        String disbursementAccountType,
        String maskedDisbursementAccountNumber,
        String disbursementReference,
        BigDecimal netDisbursementAmount) {

    public static CreditResponse from(CreditRequest credit) {
        return from(credit, List.of());
    }

    public static CreditResponse detail(CreditRequest credit) {
        return from(credit, credit.getInstallments().stream()
                .map(InstallmentResponse::from)
                .toList());
    }

    private static CreditResponse from(
            CreditRequest credit, List<InstallmentResponse> installments) {
        return new CreditResponse(
                credit.getId(),
                credit.getClientId(),
                credit.getRequestedAmount(),
                credit.getTermMonths(),
                credit.getStatus(),
                credit.getCreatedBy(),
                credit.getRiskScore(),
                credit.getRiskResult(),
                credit.getClientRiskLevel(),
                credit.getRiskEvaluationId(),
                credit.getOfficeId(),
                credit.getOfficeCode(),
                credit.getOfficeRiskLevel(),
                credit.getRequiredApprovalRole(),
                credit.isApprovalOfficeScoped(),
                credit.getApprovedBy(),
                credit.getApprovalReason(),
                credit.isOverrideApplied(),
                credit.getApprovedAt(),
                credit.getRejectedBy(),
                credit.getRejectedAt(),
                credit.getRejectionReason(),
                credit.getRiskAttempt(),
                credit.getRiskReturnReason(),
                credit.getRiskGroup(),
                credit.getAmortizationMethod(),
                credit.getAnnualInterestRate(),
                credit.getTotalInterest(),
                credit.getTotalPayable(),
                credit.getFirstDueDate(),
                credit.getFinalDueDate(),
                credit.getPlanFrozenAt(),
                credit.getMonthlyIncome(),
                credit.getOtherMonthlyObligations(),
                credit.getIncomeProofReference(),
                credit.isApplicantPep(),
                credit.isApplicantForeignTaxResident(),
                CoDebtorResponse.from(credit),
                credit.getMonthlyPayment(),
                credit.getPaymentToIncomeRatio(),
                credit.getDebtToIncomeRatio(),
                credit.getFinancialDecision(),
                credit.getFinancialEvaluationReason(),
                credit.getPolicyMinimumMonthlyIncome(),
                credit.getPolicyMaxPaymentToIncomeRatio(),
                credit.getPolicyMaxDebtToIncomeRatio(),
                credit.isPolicyRequireCodebtorBelowMinimumIncome(),
                credit.isComplianceRequired(),
                credit.getComplianceStatus(),
                credit.getComplianceReviewedBy(),
                credit.getComplianceReviewedAt(),
                credit.getComplianceNotes(),
                installments,
                credit.getDisbursedBy(),
                credit.getDisbursedAt(),
                credit.getDisbursementBankName(),
                credit.getDisbursementAccountType() == null
                        ? null : credit.getDisbursementAccountType().name(),
                credit.getMaskedDisbursementAccountNumber(),
                credit.getDisbursementReference(),
                credit.getNetDisbursementAmount());
    }
}
