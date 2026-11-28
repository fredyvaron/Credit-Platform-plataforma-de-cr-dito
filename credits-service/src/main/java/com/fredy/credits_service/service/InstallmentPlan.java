package com.fredy.credits_service.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record InstallmentPlan(
        List<PlannedInstallment> installments,
        BigDecimal totalInterest,
        BigDecimal totalPayable,
        LocalDate firstDueDate,
        LocalDate finalDueDate) {

    public record PlannedInstallment(
            int installmentNumber,
            LocalDate dueDate,
            BigDecimal openingBalance,
            BigDecimal principal,
            BigDecimal interest,
            BigDecimal total,
            BigDecimal closingBalance) {
    }
}
