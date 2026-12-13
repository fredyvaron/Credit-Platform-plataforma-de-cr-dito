package com.fredy.policies_service;

import com.fredy.policies_service.dto.ActivePolicyRulesResponse;
import com.fredy.policies_service.dto.ApprovalRuleRequest;
import com.fredy.policies_service.dto.PolicyRequest;
import com.fredy.policies_service.dto.PolicyRuleConditionRequest;
import com.fredy.policies_service.dto.PolicyRuleRequest;
import com.fredy.policies_service.entity.PolicyRule;
import com.fredy.policies_service.entity.PolicyVariable;
import com.fredy.policies_service.entity.RiskPolicy;
import com.fredy.policies_service.repository.PolicyAuditRepository;
import com.fredy.policies_service.repository.PolicyVariableRepository;
import com.fredy.policies_service.repository.RiskPolicyRepository;
import com.fredy.policies_service.service.MinimumWageService;
import com.fredy.policies_service.service.PolicyRuleFactory;
import com.fredy.policies_service.service.RiskGroupService;
import com.fredy.policies_service.service.RiskPolicyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PolicyRulesTest {
    private final RiskPolicyRepository repository = mock(RiskPolicyRepository.class);
    private final PolicyVariableRepository variables = mock(PolicyVariableRepository.class);
    private final MinimumWageService minimumWages = mock(MinimumWageService.class);
    private final PolicyRuleFactory factory = new PolicyRuleFactory(variables);
    private final RiskGroupService riskGroups = mock(RiskGroupService.class);
    private final RiskPolicyService service = new RiskPolicyService(
            repository, mock(PolicyAuditRepository.class), minimumWages, factory, variables, riskGroups);

    @BeforeEach
    void setUp() {
        when(variables.findAll()).thenReturn(catalog());
        when(minimumWages.currentBaseSalary()).thenReturn(new BigDecimal("1750905.00"));
        when(minimumWages.currentYear()).thenReturn(2026);
        when(repository.saveAndFlush(any(RiskPolicy.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    static List<PolicyVariable> catalog() {
        return List.of(
                new PolicyVariable("CLIENT_TYPE", "Tipo de cliente", "TEXT"),
                new PolicyVariable("APPLICANT_AGE", "Edad", "NUMBER"),
                new PolicyVariable("RISK_GROUP", "Grupo de riesgo", "TEXT"),
                new PolicyVariable("MONTHLY_INCOME", "Ingreso mensual", "NUMBER"),
                new PolicyVariable("REQUESTED_AMOUNT", "Monto solicitado", "NUMBER"),
                derived("PAYMENT_RATIO", "REQUESTED_AMOUNT / MONTHLY_INCOME", "ANALYSIS"),
                onlyIn(new PolicyVariable("INCOME_PROOF_DOCUMENTS", "Soportes", "NUMBER"), "APPROVAL,DISBURSEMENT"),
                inactive(new PolicyVariable("OLD_FLAG", "Antigua", "TEXT")));
    }

    private static PolicyVariable derived(String code, String expression, String stages) {
        PolicyVariable variable = new PolicyVariable(code, code, "NUMBER");
        variable.setSourceType(PolicyVariable.DERIVED);
        variable.setExpression(expression);
        variable.setStages(stages);
        return variable;
    }

    private static PolicyVariable onlyIn(PolicyVariable variable, String stages) {
        variable.setStages(stages);
        return variable;
    }

    private static PolicyVariable inactive(PolicyVariable variable) {
        variable.setStatus("INACTIVE");
        return variable;
    }

    private static PolicyRuleRequest rule(String stage, String action, String role, PolicyRuleConditionRequest... conditions) {
        return new PolicyRuleRequest("RULE_X", "Regla", "Mensaje", action, List.of(conditions), stage, role);
    }

    private static PolicyRuleConditionRequest grouped(int group, String variable, String operator, String value) {
        return new PolicyRuleConditionRequest(variable, operator, value, null, null, group, null);
    }

    @Test
    void stageRulesAcceptOrGroupsNewOperatorsAndVariableComparison() {
        PolicyRule approval = factory.build(List.of(rule("APPROVAL", "REQUIRE_ROLE", "GERENTE_SUCURSAL",
                grouped(0, "REQUESTED_AMOUNT", "BETWEEN", " 5000000 , 20000000 "),
                grouped(1, "RISK_GROUP", "NOT_IN", "GR1, GR2"),
                new PolicyRuleConditionRequest("REQUESTED_AMOUNT", "GT", null, null,
                        new BigDecimal("10"), 1, "MONTHLY_INCOME")))).getFirst();

        assertEquals("APPROVAL", approval.getStage());
        assertEquals("GERENTE_SUCURSAL", approval.getRequiredRole());
        var conditions = List.copyOf(approval.getConditions());
        assertEquals("5000000,20000000", conditions.get(0).getLiteralValue());
        assertEquals("GR1,GR2", conditions.get(1).getLiteralValue());
        assertEquals(1, conditions.get(2).getGroupIndex());
        assertEquals("MONTHLY_INCOME", conditions.get(2).getCompareVariableCode());

        PolicyRule disbursement = factory.build(List.of(rule("DISBURSEMENT", null, null,
                grouped(0, "INCOME_PROOF_DOCUMENTS", "LT", "1")))).getFirst();
        assertEquals("BLOCK", disbursement.getAction());

        PolicyRule analysis = factory.build(List.of(rule("ANALYSIS", "MANUAL_REVIEW", null,
                grouped(0, "PAYMENT_RATIO", "GT", "40")))).getFirst();
        assertEquals("MANUAL_REVIEW", analysis.getAction());
    }

    @Test
    void rejectsActionsVariablesAndThresholdsThatDoNotFitTheStage() {
        List<PolicyRuleRequest> invalid = List.of(
                rule("ANALYSIS", "BLOCK", null, grouped(0, "APPLICANT_AGE", "LT", "18")),
                rule("DISBURSEMENT", "REQUIRE_ROLE", "GERENTE_SUCURSAL", grouped(0, "APPLICANT_AGE", "LT", "18")),
                rule("APPROVAL", "REQUIRE_ROLE", null, grouped(0, "APPLICANT_AGE", "LT", "18")),
                rule("APPROVAL", "BLOCK", "GERENTE_SUCURSAL", grouped(0, "APPLICANT_AGE", "LT", "18")),
                rule("ANALYSIS", null, null, grouped(0, "INCOME_PROOF_DOCUMENTS", "LT", "1")),
                rule("APPROVAL", "BLOCK", null, grouped(0, "PAYMENT_RATIO", "GT", "40")),
                rule("ANALYSIS", null, null, grouped(0, "OLD_FLAG", "EQ", "X")),
                rule("ANALYSIS", null, null, grouped(0, "APPLICANT_AGE", "BETWEEN", "30,18")),
                rule("ANALYSIS", null, null, grouped(0, "APPLICANT_AGE", "BETWEEN", "18")),
                rule("ANALYSIS", null, null, new PolicyRuleConditionRequest(
                        "MONTHLY_INCOME", "GT", null, null, null, 0, "MONTHLY_INCOME")),
                rule("ANALYSIS", null, null, new PolicyRuleConditionRequest(
                        "MONTHLY_INCOME", "BETWEEN", null, null, null, 0, "REQUESTED_AMOUNT")),
                rule("ANALYSIS", null, null, new PolicyRuleConditionRequest(
                        "RISK_GROUP", "EQ", null, null, null, 0, "CLIENT_TYPE")),
                rule("ANALYSIS", null, null, new PolicyRuleConditionRequest(
                        "MONTHLY_INCOME", "GT", "5", null, null, 0, "REQUESTED_AMOUNT")));

        for (PolicyRuleRequest request : invalid) {
            assertThrows(IllegalArgumentException.class, () -> factory.build(List.of(request)), request.toString());
        }
    }

    @Test
    void activeRulesIncludeStageRoleGroupsAndDerivedFormulas() {
        RiskPolicy current = activePolicy();
        factory.build(List.of(rule("ANALYSIS", "MANUAL_REVIEW", null,
                grouped(2, "PAYMENT_RATIO", "GT", "40")))).forEach(current::addRule);
        when(repository.findFirstByActiveTrueOrderByIdDesc()).thenReturn(Optional.of(current));
        when(riskGroups.findAll()).thenReturn(List.of());

        ActivePolicyRulesResponse response = service.activeRules();

        ActivePolicyRulesResponse.Rule rule = response.rules().getFirst();
        assertEquals("ANALYSIS", rule.stage());
        assertEquals("MANUAL_REVIEW", rule.action());
        assertEquals(2, rule.conditions().getFirst().groupIndex());
        assertEquals(List.of(new ActivePolicyRulesResponse.DerivedVariable(
                "PAYMENT_RATIO", "PAYMENT_RATIO", "REQUESTED_AMOUNT / MONTHLY_INCOME")), response.derivedVariables());
    }

    @Test
    void defaultRulesAreValidAndIncludeGr7() {
        List<PolicyRule> rules = factory.build(com.fredy.policies_service.service.DefaultPolicyRules.RULES);

        assertEquals(List.of("AGE_MIN_18", "GR_LOW_INCOME"), rules.stream().map(PolicyRule::getCode).toList());
        assertEquals("GR0,GR4,GR5,GR6,GR7",
                rules.get(1).getConditions().iterator().next().getLiteralValue());
    }

    /** Las dos reglas que carga la migración 012. */
    static List<PolicyRuleRequest> initialRules() {
        return List.of(
                new PolicyRuleRequest("AGE_MIN_18", "Edad mínima", "Debe tener 18 años", null, List.of(
                        literal("CLIENT_TYPE", "EQ", "PERSONA_NATURAL"),
                        literal("APPLICANT_AGE", "LT", "18"))),
                new PolicyRuleRequest("GR_LOW_INCOME", "Grupo con ingreso bajo", "Ingreso bajo", null, List.of(
                        literal("RISK_GROUP", "IN", " GR0, GR4 ,GR5,GR6, GR7 "),
                        new PolicyRuleConditionRequest("MONTHLY_INCOME", "LT", null, "MINIMUM_WAGE_BASE", null))));
    }

    @Test
    void buildsValidRulesNormalizingValues() {
        List<PolicyRule> rules = factory.build(initialRules());

        assertEquals(2, rules.size());
        assertEquals("RETURN_FOR_CORRECTION", rules.getFirst().getAction());
        var groupCondition = rules.get(1).getConditions().iterator().next();
        assertEquals("GR0,GR4,GR5,GR6,GR7", groupCondition.getLiteralValue());
        var incomeCondition = rules.get(1).getConditions().stream().skip(1).findFirst().orElseThrow();
        assertEquals(0, BigDecimal.ONE.compareTo(incomeCondition.getMultiplier()));
        assertNull(incomeCondition.getLiteralValue());
    }

    @Test
    void rejectsInvalidRules() {
        List<List<PolicyRuleConditionRequest>> invalid = List.of(
                List.of(literal("UNKNOWN", "EQ", "x")),
                List.of(literal("APPLICANT_AGE", "IN", "18,19")),
                List.of(literal("RISK_GROUP", "LT", "GR1")),
                List.of(literal("APPLICANT_AGE", "LT", "dieciocho")),
                List.of(literal("RISK_GROUP", "IN", "GR0,,GR4")),
                List.of(new PolicyRuleConditionRequest("MONTHLY_INCOME", "LT", "100", "MINIMUM_WAGE_BASE", null)),
                List.of(new PolicyRuleConditionRequest("MONTHLY_INCOME", "LT", null, null, null)),
                List.of(new PolicyRuleConditionRequest("RISK_GROUP", "EQ", null, "MINIMUM_WAGE_BASE", null)),
                List.of(new PolicyRuleConditionRequest("MONTHLY_INCOME", "LT", null, "OTRO", null)),
                List.of(new PolicyRuleConditionRequest("MONTHLY_INCOME", "LT", "100", null, BigDecimal.TEN)));

        for (List<PolicyRuleConditionRequest> conditions : invalid) {
            assertThrows(IllegalArgumentException.class, () -> factory.build(
                    List.of(new PolicyRuleRequest("RULE_X", "Regla", "Mensaje", null, conditions))));
        }
        PolicyRuleRequest rule = initialRules().getFirst();
        assertThrows(IllegalArgumentException.class, () -> factory.build(List.of(rule, rule)));
    }

    @Test
    void newVersionKeepsCurrentRulesWhenRequestOmitsThem() {
        RiskPolicy current = activePolicy();
        factory.build(initialRules()).forEach(current::addRule);
        when(repository.findFirstByActiveTrueOrderByIdDesc()).thenReturn(Optional.of(current));

        RiskPolicy saved = service.saveCurrent(request(null), "gerente", "GERENTE_RIESGO");

        assertEquals(List.of("AGE_MIN_18", "GR_LOW_INCOME"),
                saved.getRules().stream().map(PolicyRule::getCode).toList());
        assertTrue(saved.getRules().stream().noneMatch(rule -> current.getRules().contains(rule)));
        assertEquals(2, current.getRules().size());
    }

    @Test
    void newVersionReplacesRulesWhenRequestSendsThem() {
        RiskPolicy current = activePolicy();
        factory.build(initialRules()).forEach(current::addRule);
        when(repository.findFirstByActiveTrueOrderByIdDesc()).thenReturn(Optional.of(current));

        RiskPolicy saved = service.saveCurrent(request(List.of()), "gerente", "GERENTE_RIESGO");

        assertTrue(saved.getRules().isEmpty());
        assertEquals(2, current.getRules().size());
    }

    @Test
    void invalidRulesDoNotCreateVersion() {
        when(repository.findFirstByActiveTrueOrderByIdDesc()).thenReturn(Optional.of(activePolicy()));

        assertThrows(IllegalArgumentException.class, () -> service.saveCurrent(request(List.of(
                new PolicyRuleRequest("BAD", "Mala", "x", null, List.of(literal("UNKNOWN", "EQ", "1"))))),
                "gerente", "GERENTE_RIESGO"));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void activeRulesResolveMinimumWageThreshold() {
        RiskPolicy current = activePolicy();
        current.setRevision(5);
        factory.build(initialRules()).forEach(current::addRule);
        when(repository.findFirstByActiveTrueOrderByIdDesc()).thenReturn(Optional.of(current));
        com.fredy.policies_service.entity.RiskGroup active = new com.fredy.policies_service.entity.RiskGroup();
        active.setCode("GR1");
        active.setName("Riesgo muy bajo");
        active.setMinScore(851);
        active.setMaxScore(999);
        active.setRiskLevel("LOW");
        active.setDecision("STANDARD_FLOW");
        active.setStatus("ACTIVE");
        com.fredy.policies_service.entity.RiskGroup inactive = new com.fredy.policies_service.entity.RiskGroup();
        inactive.setCode("GR9");
        inactive.setStatus("INACTIVE");
        when(riskGroups.findAll()).thenReturn(List.of(active, inactive));

        ActivePolicyRulesResponse response = service.activeRules();

        assertEquals(List.of(new ActivePolicyRulesResponse.RiskGroupBand(
                        "GR1", "Riesgo muy bajo", 851, 999, "LOW", "STANDARD_FLOW")),
                response.riskGroups());

        assertEquals(1L, response.policyId());
        assertEquals(5, response.revision());
        ActivePolicyRulesResponse.Condition income = response.rules().get(1).conditions().get(1);
        assertEquals("1750905.00", income.threshold());
        assertEquals("MINIMUM_WAGE_BASE", income.referenceCode());
        assertEquals(2026, income.referenceYear());
        assertEquals("Ingreso mensual", income.variableLabel());
        ActivePolicyRulesResponse.Condition age = response.rules().getFirst().conditions().get(1);
        assertEquals("18", age.threshold());
        assertNull(age.referenceCode());
    }

    private static PolicyRuleConditionRequest literal(String variable, String operator, String value) {
        return new PolicyRuleConditionRequest(variable, operator, value, null, null);
    }

    private static RiskPolicy activePolicy() {
        RiskPolicy policy = new RiskPolicy();
        policy.setId(1L);
        policy.setPolicyName("Vigente");
        policy.setMinScore(60);
        policy.setMaxAmountAutoApprove(new BigDecimal("5000000"));
        policy.setActive(true);
        policy.setRevision(1);
        return policy;
    }

    private static PolicyRequest request(List<PolicyRuleRequest> rules) {
        ApprovalRuleRequest catchAll = new ApprovalRuleRequest(
                BigDecimal.ZERO, null, null, null, null, "ANALISTA_RIESGOS", false, 0, true);
        return new PolicyRequest("Nueva", 60, new BigDecimal("5000000"), 80, 60, List.of(catchAll),
                null, null, null, null, new BigDecimal("1750905.00"), null, null, null, "Cambio", rules);
    }
}
