package com.fredy.credits_service.dto;

import com.fredy.credits_service.entity.CreditInstallment;

import java.math.BigDecimal;
import java.time.LocalDate;

public record InstallmentResponse(
        Integer installmentNumber,
        LocalDate dueDate,
        BigDecimal openingBalance,
        BigDecimal principal,
        BigDecimal interest,
        BigDecimal total,
        BigDecimal closingBalance) {

    public static InstallmentResponse from(CreditInstallment installment) {
        return new InstallmentResponse(
                installment.getInstallmentNumber(),
                installment.getDueDate(),
                installment.getOpeningBalance(),
                installment.getPrincipal(),
                installment.getInterest(),
                installment.getTotal(),
                installment.getClosingBalance());
    }
}
