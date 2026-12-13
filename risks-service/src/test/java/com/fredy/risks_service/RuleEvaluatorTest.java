package com.fredy.risks_service;

import com.fredy.risks_service.client.PolicyRulesSnapshot;
import com.fredy.risks_service.service.policy.RuleEvaluator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RuleEvaluatorTest {
    private final RuleEvaluator evaluator = new RuleEvaluator();

    @Test
    void numericOperatorsCompareDecimalValues() {
        assertFires("NUMBER", "LT", "18", "17.99", true);
        assertFires("NUMBER", "LT", "18", "18.00", false);
        assertFires("NUMBER", "LTE", "18", "18", true);
        assertFires("NUMBER", "GT", "18", "18.01", true);
        assertFires("NUMBER", "GTE", "18", "17", false);
        assertFires("NUMBER", "EQ", "18.0", "18", true);
    }

    @Test
    void textOperatorsMatchExactValues() {
        assertFires("TEXT", "EQ", "PERSONA_NATURAL", "PERSONA_NATURAL", true);
        assertFires("TEXT", "EQ", "PERSONA_NATURAL", "persona_natural", false);
        assertFires("TEXT", "IN", "GR0,GR4,GR7", "GR7", true);
        assertFires("TEXT", "IN", "GR0,GR4,GR7", "GR1", false);
    }

    @Test
    void ruleNeedsAllConditionsAndMissingFactsNeverMatch() {
        PolicyRulesSnapshot.Rule rule = new PolicyRulesSnapshot.Rule("R", "R", "m", "RETURN_FOR_CORRECTION", List.of(
                condition("A", "NUMBER", "LT", "18"),
                condition("B", "TEXT", "EQ", "X")));
        Map<String, String> facts = new HashMap<>();
        facts.put("A", "10");
        facts.put("B", "Y");
        assertTrue(evaluator.evaluate(List.of(rule), facts).isEmpty());

        facts.put("B", "X");
        assertEquals(1, evaluator.evaluate(List.of(rule), facts).size());

        facts.put("A", null);
        assertTrue(evaluator.evaluate(List.of(rule), facts).isEmpty());
    }

    @Test
    void betweenAndNotInOperators() {
        assertFires("NUMBER", "BETWEEN", "5000000,20000000", "5000000", true);
        assertFires("NUMBER", "BETWEEN", "5000000,20000000", "20000000.00", true);
        assertFires("NUMBER", "BETWEEN", "5000000,20000000", "20000000.01", false);
        assertFires("TEXT", "NOT_IN", "GR1,GR2", "GR5", true);
        assertFires("TEXT", "NOT_IN", "GR1,GR2", "GR2", false);
    }

    @Test
    void groupsAreCombinedWithOrAndReportTheMatchingGroup() {
        PolicyRulesSnapshot.Rule rule = new PolicyRulesSnapshot.Rule("R", "R", "m", "BLOCK", List.of(
                grouped(0, "A", "NUMBER", "GT", "100"),
                grouped(0, "B", "TEXT", "EQ", "X"),
                grouped(1, "C", "NUMBER", "LT", "1")), "APPROVAL", null);

        assertTrue(evaluator.evaluate(List.of(rule), Map.of("A", "150", "B", "Y", "C", "3")).isEmpty());
        List<RuleEvaluator.FiredRule> fired = evaluator.evaluate(List.of(rule), Map.of("A", "150", "B", "Y", "C", "0"));
        assertEquals(1, fired.size());
        assertEquals(List.of("C"), fired.getFirst().conditions().stream()
                .map(condition -> condition.condition().variableCode()).toList());
        assertEquals(2, evaluator.evaluate(List.of(rule), Map.of("A", "150", "B", "X", "C", "9"))
                .getFirst().conditions().size());
    }

    @Test
    void comparesAgainstAnotherVariableTimesMultiplier() {
        PolicyRulesSnapshot.Condition amountAboveTenIncomes = new PolicyRulesSnapshot.Condition(
                "REQUESTED_AMOUNT", "Monto", "NUMBER", "GT", null, null, null, null,
                new BigDecimal("10"), 0, "MONTHLY_INCOME", "Ingreso");
        PolicyRulesSnapshot.Rule rule = new PolicyRulesSnapshot.Rule(
                "R", "R", "m", "MANUAL_REVIEW", List.of(amountAboveTenIncomes));

        List<RuleEvaluator.FiredRule> fired = evaluator.evaluate(
                List.of(rule), Map.of("REQUESTED_AMOUNT", "30000001", "MONTHLY_INCOME", "3000000"));
        assertEquals("30000000", fired.getFirst().conditions().getFirst().threshold());
        assertTrue(evaluator.evaluate(
                List.of(rule), Map.of("REQUESTED_AMOUNT", "30000000", "MONTHLY_INCOME", "3000000")).isEmpty());
        assertTrue(evaluator.evaluate(List.of(rule), Map.of("REQUESTED_AMOUNT", "1")).isEmpty(),
                "sin la otra variable la condición no se cumple");
    }

    @Test
    void derivedVariablesAreComputedAndMissingDataLeavesThemAbsent() {
        List<PolicyRulesSnapshot.DerivedVariable> derived = List.of(
                new PolicyRulesSnapshot.DerivedVariable("RATIO", "Razón", "REQUESTED_AMOUNT / (MONTHLY_INCOME * 12)"),
                new PolicyRulesSnapshot.DerivedVariable("NEEDS_DEBT", "Deuda", "OTHER_MONTHLY_OBLIGATIONS + 1"));
        Map<String, String> facts = new HashMap<>();
        facts.put("REQUESTED_AMOUNT", "6000000");
        facts.put("MONTHLY_INCOME", "1000000");
        facts.put("CLIENT_TYPE", "PERSONA_NATURAL");

        Map<String, String> result = evaluator.withDerived(facts, derived);

        assertEquals("0.5", result.get("RATIO"));
        assertNull(result.get("NEEDS_DEBT"));
        facts.put("MONTHLY_INCOME", "0");
        assertNull(evaluator.withDerived(facts, derived).get("RATIO"), "división por cero");
    }

    @Test
    void nonNumericFactNeverMatchesANumericCondition() {
        assertFalse(RuleEvaluatorTest.fires(evaluator, "NUMBER", "LT", "18", "abc"));
    }

    private static boolean fires(RuleEvaluator evaluator, String type, String operator, String threshold, String actual) {
        PolicyRulesSnapshot.Rule rule = new PolicyRulesSnapshot.Rule("R", "R", "m", "RETURN_FOR_CORRECTION",
                List.of(condition("V", type, operator, threshold)));
        return !evaluator.evaluate(List.of(rule), Map.of("V", actual)).isEmpty();
    }

    private static PolicyRulesSnapshot.Condition grouped(
            int group, String variable, String type, String operator, String value) {
        return new PolicyRulesSnapshot.Condition(
                variable, variable, type, operator, value, null, null, null, null, group, null, null);
    }

    private void assertFires(String type, String operator, String threshold, String actual, boolean expected) {
        PolicyRulesSnapshot.Rule rule = new PolicyRulesSnapshot.Rule("R", "R", "m", "RETURN_FOR_CORRECTION",
                List.of(condition("V", type, operator, threshold)));
        assertEquals(expected, !evaluator.evaluate(List.of(rule), Map.of("V", actual)).isEmpty(),
                type + " " + operator + " " + threshold + " vs " + actual);
    }

    private static PolicyRulesSnapshot.Condition condition(String variable, String type, String operator, String value) {
        return new PolicyRulesSnapshot.Condition(variable, variable, type, operator, value, null, null, null, null);
    }
}
