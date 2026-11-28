package com.fredy.credits_service;

import com.fredy.credits_service.entity.AmortizationMethod;
import com.fredy.credits_service.service.InstallmentPlan;
import com.fredy.credits_service.service.InstallmentPlanCalculator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InstallmentPlanCalculatorTest {
    private final InstallmentPlanCalculator calculator = new InstallmentPlanCalculator();
    private final LocalDate baseDate = LocalDate.of(2026, 1, 15);

    @Test
    void frenchPlanKeepsPrincipalAndMonthlyDatesConsistent() {
        InstallmentPlan plan = calculator.calculate(
                new BigDecimal("12000.00"),
                12,
                new BigDecimal("12.00"),
                AmortizationMethod.FRENCH,
                baseDate);

        assertEquals(12, plan.installments().size());
        assertMoney("12000.00", plan.installments().stream()
                .map(InstallmentPlan.PlannedInstallment::principal)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        assertTrue(plan.totalInterest().signum() > 0);
        assertMoney("12000.00", plan.totalPayable().subtract(plan.totalInterest()));
        assertEquals(baseDate.plusMonths(1), plan.firstDueDate());
        assertEquals(baseDate.plusMonths(12), plan.finalDueDate());

        BigDecimal regularPayment = plan.installments().getFirst().total();
        for (int index = 0; index < plan.installments().size() - 1; index++) {
            InstallmentPlan.PlannedInstallment row = plan.installments().get(index);
            assertMoney(regularPayment.toPlainString(), row.total());
            assertMoney(row.openingBalance().subtract(row.principal()).toPlainString(),
                    row.closingBalance());
            assertMoney(row.principal().add(row.interest()).toPlainString(), row.total());
        }
        assertMoney("0.00", plan.installments().getLast().closingBalance());
    }

    @Test
    void germanPlanAmortizesConstantPrincipalAndDecliningInterest() {
        InstallmentPlan plan = calculator.calculate(
                new BigDecimal("12000.00"),
                12,
                new BigDecimal("18.00"),
                AmortizationMethod.GERMAN,
                baseDate);

        assertMoney("1000.00", plan.installments().getFirst().principal());
        assertMoney("1000.00", plan.installments().get(10).principal());
        assertMoney("1000.00", plan.installments().getLast().principal());
        assertTrue(plan.installments().getFirst().interest()
                .compareTo(plan.installments().getLast().interest()) > 0);
        assertTrue(plan.installments().getFirst().total()
                .compareTo(plan.installments().getLast().total()) > 0);
    }

    @Test
    void americanPlanPaysInterestAndBulletPrincipalAtTheEnd() {
        InstallmentPlan plan = calculator.calculate(
                new BigDecimal("12000.00"),
                12,
                new BigDecimal("12.00"),
                AmortizationMethod.AMERICAN,
                baseDate);

        for (int index = 0; index < 11; index++) {
            assertMoney("0.00", plan.installments().get(index).principal());
            assertMoney("120.00", plan.installments().get(index).interest());
            assertMoney("120.00", plan.installments().get(index).total());
        }
        assertMoney("12000.00", plan.installments().getLast().principal());
        assertMoney("12120.00", plan.installments().getLast().total());
        assertMoney("1440.00", plan.totalInterest());
        assertMoney("13440.00", plan.totalPayable());
    }

    @Test
    void zeroRateStillProducesExactPrincipal() {
        InstallmentPlan plan = calculator.calculate(
                new BigDecimal("10000.01"),
                7,
                BigDecimal.ZERO,
                AmortizationMethod.FRENCH,
                baseDate);

        assertMoney("0.00", plan.totalInterest());
        assertMoney("10000.01", plan.installments().stream()
                .map(InstallmentPlan.PlannedInstallment::principal)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        assertMoney("0.00", plan.installments().getLast().closingBalance());
    }

    @Test
    void rejectsInvalidInputs() {
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(
                BigDecimal.ZERO, 12, new BigDecimal("12.00"), AmortizationMethod.FRENCH, baseDate));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(
                new BigDecimal("1000"), 0, new BigDecimal("12.00"), AmortizationMethod.FRENCH, baseDate));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(
                new BigDecimal("1000"), 12, new BigDecimal("-1"), AmortizationMethod.FRENCH, baseDate));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(
                new BigDecimal("1000"), 12, new BigDecimal("12.00"), null, baseDate));
    }

    private void assertMoney(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                () -> "Esperado " + expected + " pero fue " + actual);
    }

    private void assertMoney(String expected, String actual) {
        assertMoney(expected, new BigDecimal(actual));
    }
}
