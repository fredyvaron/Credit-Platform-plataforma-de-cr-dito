package com.fredy.risks_service;

import com.fredy.risks_service.client.PolicyClient;
import com.fredy.risks_service.client.PolicyRulesSnapshot;
import com.fredy.risks_service.dto.StageEvaluationRequest;
import com.fredy.risks_service.dto.StageEvaluationResponse;
import com.fredy.risks_service.entity.RiskEvaluation;
import com.fredy.risks_service.entity.StageEvaluation;
import com.fredy.risks_service.repository.RiskEvaluationRepository;
import com.fredy.risks_service.repository.StageEvaluationRepository;
import com.fredy.risks_service.repository.StageEvaluationResultRepository;
import com.fredy.risks_service.service.StageEvaluationService;
import com.fredy.risks_service.service.policy.ProviderVariables;
import com.fredy.risks_service.service.policy.RuleEvaluator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StageEvaluationServiceTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-05T15:00:00Z"), ZoneOffset.UTC);

    private final StageEvaluationRepository repository = mock(StageEvaluationRepository.class);
    private final StageEvaluationResultRepository results = mock(StageEvaluationResultRepository.class);
    private final RiskEvaluationRepository analysis = mock(RiskEvaluationRepository.class);
    private final PolicyClient policyClient = mock(PolicyClient.class);
    private final StageEvaluationService service = new StageEvaluationService(repository, results, analysis,
            policyClient, new RuleEvaluator(), new ProviderVariables(CLOCK), CLOCK);

    @BeforeEach
    void setUp() {
        RiskEvaluation previous = new RiskEvaluation();
        previous.setRiskGroup("GR4");
        previous.setBureauScore(550);
        when(analysis.findFirstByCreditRequestIdAndEvaluationKeyIsNotNullOrderByIdDesc(10L))
                .thenReturn(Optional.of(previous));
        when(repository.save(any(StageEvaluation.class))).thenAnswer(invocation -> {
            StageEvaluation evaluation = invocation.getArgument(0);
            evaluation.setId(3L);
            return evaluation;
        });
        when(results.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        when(policyClient.findActiveRules()).thenReturn(new PolicyRulesSnapshot(1L, 6, List.of(), List.of(
                rule("NO_PROOF", "BLOCK", null, "DISBURSEMENT", condition("INCOME_PROOF_DOCUMENTS", "NUMBER", "LT", "1")),
                rule("HIGH_GROUP", "REQUIRE_ROLE", "GERENTE_SUCURSAL", "APPROVAL",
                        condition("RISK_GROUP", "TEXT", "IN", "GR4,GR5")),
                rule("HIGH_DTI", "REQUIRE_ROLE", "DIRECTOR_SUCURSAL", "APPROVAL",
                        condition("DEBT_RATIO", "NUMBER", "GT", "0.4")),
                rule("AGE", "RETURN_FOR_CORRECTION", null, "ANALYSIS", condition("APPLICANT_AGE", "NUMBER", "LT", "99"))),
                List.of(new PolicyRulesSnapshot.DerivedVariable("DEBT_RATIO", "Deuda",
                        "OTHER_MONTHLY_OBLIGATIONS / MONTHLY_INCOME"))));
    }

    @Test
    void approvalRequiresEveryRoleOfFiredRulesUsingGroupFromAnalysis() {
        StageEvaluationResponse response = service.evaluate(request("APPROVAL", "500000", 1));

        assertEquals("REQUIRE_ROLE", response.outcome());
        assertEquals(List.of("GERENTE_SUCURSAL", "DIRECTOR_SUCURSAL"), response.requiredRoles());
        assertEquals("GR4", response.riskGroup());
        assertEquals(6, response.policyRevision());
        assertEquals(List.of("HIGH_GROUP", "HIGH_DTI"),
                response.firedConditions().stream().map(StageEvaluationResponse.Condition::ruleCode).toList(),
                "solo reglas de la etapa pedida");
        assertEquals("0.5", response.firedConditions().get(1).actualValue());
    }

    @Test
    void disbursementBlocksWithoutIncomeProofAndPassesWithIt() {
        assertEquals("BLOCK", service.evaluate(request("DISBURSEMENT", "0", 0)).outcome());

        StageEvaluationResponse passed = service.evaluate(request("DISBURSEMENT", "0", 2));
        assertEquals("PASS", passed.outcome());
        assertTrue(passed.requiredRoles().isEmpty());
        assertTrue(passed.firedConditions().isEmpty());
    }

    @Test
    void withoutAnalysisEvaluationGroupRulesDoNotFire() {
        when(analysis.findFirstByCreditRequestIdAndEvaluationKeyIsNotNullOrderByIdDesc(10L)).thenReturn(Optional.empty());

        StageEvaluationResponse response = service.evaluate(request("APPROVAL", "0", 1));

        assertEquals("PASS", response.outcome());
    }

    @Test
    void historyWithoutEvaluationsSkipsResultQuery() {
        when(repository.findAllByCreditRequestIdOrderByIdDesc(10L)).thenReturn(List.of());

        assertTrue(service.history(10L).isEmpty());
        verify(results, never()).findAllByStageEvaluationIdInOrderByStageEvaluationIdAscPositionAsc(anyList());
    }

    private static StageEvaluationRequest request(String stage, String obligations, int documents) {
        return new StageEvaluationRequest(10L, stage, "gerente", "GERENTE_SUCURSAL", new BigDecimal("8000000"),
                24, "PERSONA_NATURAL", LocalDate.of(1990, 1, 1), new BigDecimal("1000000"),
                new BigDecimal(obligations), null, null, documents);
    }

    private static PolicyRulesSnapshot.Rule rule(
            String code, String action, String role, String stage, PolicyRulesSnapshot.Condition condition) {
        return new PolicyRulesSnapshot.Rule(code, code, "Mensaje " + code, action, List.of(condition), stage, role);
    }

    private static PolicyRulesSnapshot.Condition condition(String variable, String type, String operator, String value) {
        return new PolicyRulesSnapshot.Condition(variable, variable, type, operator, value, null, null, null, null);
    }
}
