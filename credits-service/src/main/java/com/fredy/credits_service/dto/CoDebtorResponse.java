package com.fredy.credits_service.dto;

import com.fredy.credits_service.entity.CreditRequest;

import java.math.BigDecimal;

public record CoDebtorResponse(
        String fullName,
        String documentNumber,
        BigDecimal monthlyIncome,
        BigDecimal otherMonthlyObligations,
        String incomeProofReference,
        boolean consent,
        boolean pep,
        boolean foreignTaxResident) {

    public static CoDebtorResponse from(CreditRequest credit) {
        if (!credit.isCoDebtorUsed()) {
            return null;
        }
        return new CoDebtorResponse(
                credit.getCoDebtorFullName(),
                credit.getCoDebtorDocumentNumber(),
                credit.getCoDebtorMonthlyIncome(),
                credit.getCoDebtorOtherMonthlyObligations(),
                credit.getCoDebtorIncomeProofReference(),
                credit.isCoDebtorConsent(),
                credit.isCoDebtorPep(),
                credit.isCoDebtorForeignTaxResident());
    }
}
