package com.fredy.credits_service.service;

import com.fredy.credits_service.entity.AmortizationMethod;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Component
public class InstallmentPlanCalculator {
    private static final MathContext CALCULATION_CONTEXT = MathContext.DECIMAL128;
    private static final BigDecimal ONE = BigDecimal.ONE;
    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private static final int MONEY_SCALE = 2;

    public InstallmentPlan calculate(
            BigDecimal principal,
            int termMonths,
            BigDecimal annualInterestRate,
            AmortizationMethod method,
            LocalDate baseDate) {
        if (principal == null || principal.signum() <= 0) {
            throw new IllegalArgumentException("El monto del crédito debe ser mayor que cero");
        }
        if (termMonths < 1 || termMonths > 120) {
            throw new IllegalArgumentException("El plazo debe estar entre 1 y 120 meses");
        }
        if (annualInterestRate == null
                || annualInterestRate.signum() < 0
                || annualInterestRate.compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException("La tasa anual debe estar entre 0 y 100");
        }
        if (method == null) {
            throw new IllegalArgumentException("El método de amortización es obligatorio");
        }
        if (baseDate == null) {
            throw new IllegalArgumentException("La fecha base del cronograma es obligatoria");
        }

        BigDecimal monthlyRate = annualInterestRate.divide(
                new BigDecimal("1200"), 12, RoundingMode.HALF_UP);
        return switch (method) {
            case FRENCH -> french(principal, termMonths, monthlyRate, baseDate);
            case GERMAN -> german(principal, termMonths, monthlyRate, baseDate);
            case AMERICAN -> american(principal, termMonths, monthlyRate, baseDate);
        };
    }

    private InstallmentPlan french(
            BigDecimal principal, int termMonths, BigDecimal monthlyRate, LocalDate baseDate) {
        BigDecimal payment = monthlyRate.signum() == 0
                ? principal.divide(BigDecimal.valueOf(termMonths), MONEY_SCALE, RoundingMode.HALF_UP)
                : frenchPayment(principal, termMonths, monthlyRate);
        List<InstallmentPlan.PlannedInstallment> rows = new ArrayList<>(termMonths);
        BigDecimal balance = money(principal);
        BigDecimal totalInterest = ZERO;

        for (int number = 1; number <= termMonths; number++) {
            BigDecimal interest = money(balance.multiply(monthlyRate));
            BigDecimal principalPart;
            if (number == termMonths) {
                principalPart = balance;
            } else {
                principalPart = payment.subtract(interest);
                if (principalPart.signum() < 0) {
                    principalPart = ZERO;
                }
                if (principalPart.compareTo(balance) > 0) {
                    principalPart = balance;
                }
            }
            principalPart = money(principalPart);
            BigDecimal total = money(principalPart.add(interest));
            BigDecimal closing = money(balance.subtract(principalPart));
            rows.add(new InstallmentPlan.PlannedInstallment(
                    number, baseDate.plusMonths(number), balance, principalPart, interest, total, closing));
            totalInterest = totalInterest.add(interest);
            balance = closing;
        }

        return plan(rows, principal, totalInterest);
    }

    private InstallmentPlan german(
            BigDecimal principal, int termMonths, BigDecimal monthlyRate, LocalDate baseDate) {
        BigDecimal regularPrincipal = principal.divide(
                BigDecimal.valueOf(termMonths), MONEY_SCALE, RoundingMode.HALF_UP);
        List<InstallmentPlan.PlannedInstallment> rows = new ArrayList<>(termMonths);
        BigDecimal balance = money(principal);
        BigDecimal totalInterest = ZERO;

        for (int number = 1; number <= termMonths; number++) {
            BigDecimal interest = money(balance.multiply(monthlyRate));
            BigDecimal principalPart = number == termMonths ? balance : regularPrincipal;
            principalPart = money(principalPart);
            BigDecimal total = money(principalPart.add(interest));
            BigDecimal closing = money(balance.subtract(principalPart));
            rows.add(new InstallmentPlan.PlannedInstallment(
                    number, baseDate.plusMonths(number), balance, principalPart, interest, total, closing));
            totalInterest = totalInterest.add(interest);
            balance = closing;
        }

        return plan(rows, principal, totalInterest);
    }

    private InstallmentPlan american(
            BigDecimal principal, int termMonths, BigDecimal monthlyRate, LocalDate baseDate) {
        List<InstallmentPlan.PlannedInstallment> rows = new ArrayList<>(termMonths);
        BigDecimal balance = money(principal);
        BigDecimal totalInterest = ZERO;

        for (int number = 1; number <= termMonths; number++) {
            BigDecimal interest = money(balance.multiply(monthlyRate));
            BigDecimal principalPart = number == termMonths ? balance : ZERO;
            BigDecimal total = money(principalPart.add(interest));
            BigDecimal closing = money(balance.subtract(principalPart));
            rows.add(new InstallmentPlan.PlannedInstallment(
                    number, baseDate.plusMonths(number), balance, principalPart, interest, total, closing));
            totalInterest = totalInterest.add(interest);
            if (number == termMonths) {
                balance = closing;
            }
        }

        return plan(rows, principal, totalInterest);
    }

    private BigDecimal frenchPayment(
            BigDecimal principal, int termMonths, BigDecimal monthlyRate) {
        BigDecimal factor = ONE.add(monthlyRate).pow(termMonths, CALCULATION_CONTEXT);
        BigDecimal numerator = principal
                .multiply(monthlyRate, CALCULATION_CONTEXT)
                .multiply(factor, CALCULATION_CONTEXT);
        BigDecimal denominator = factor.subtract(ONE, CALCULATION_CONTEXT);
        return numerator.divide(denominator, MONEY_SCALE, RoundingMode.HALF_UP);
    }

    private InstallmentPlan plan(
            List<InstallmentPlan.PlannedInstallment> rows,
            BigDecimal principal,
            BigDecimal totalInterest) {
        BigDecimal interest = money(totalInterest);
        return new InstallmentPlan(
                List.copyOf(rows),
                interest,
                money(principal.add(interest)),
                rows.getFirst().dueDate(),
                rows.getLast().dueDate());
    }

    private BigDecimal money(BigDecimal value) {
        return value.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }
}
