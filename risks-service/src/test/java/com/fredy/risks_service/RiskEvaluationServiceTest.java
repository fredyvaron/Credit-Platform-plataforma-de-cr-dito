package com.fredy.risks_service;

import com.fredy.risks_service.client.PolicyClient;
import com.fredy.risks_service.client.PolicyRulesSnapshot;
import com.fredy.risks_service.client.PolicySnapshot;
import com.fredy.risks_service.client.bureau.BureauClient;
import com.fredy.risks_service.client.bureau.BureauReport;
import com.fredy.risks_service.dto.EvaluateRiskRequest;
import com.fredy.risks_service.dto.RiskEvaluationRequest;
import com.fredy.risks_service.dto.RiskEvaluationResponse;
import com.fredy.risks_service.entity.RiskEvaluation;
import com.fredy.risks_service.entity.RiskEvaluationRuleResult;
import com.fredy.risks_service.repository.RiskEvaluationRepository;
import com.fredy.risks_service.repository.RiskEvaluationRuleResultRepository;
import com.fredy.risks_service.service.RiskEvaluationService;
import com.fredy.risks_service.service.RiskMetrics;
import com.fredy.risks_service.service.policy.ProviderVariables;
import com.fredy.risks_service.service.policy.RuleEvaluator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class RiskEvaluationServiceTest {
    /** 2026-12-05 en Bogotá. */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-05T15:00:00Z"), ZoneOffset.UTC);
    private static final String MINIMUM_WAGE = "1750905.00";

    private final RiskEvaluationRepository repository = mock(RiskEvaluationRepository.class);
    private final RiskEvaluationRuleResultRepository ruleResults = mock(RiskEvaluationRuleResultRepository.class);
    private final PolicyClient policyClient = mock(PolicyClient.class);
    private final BureauClient bureau = mock(BureauClient.class);
    private final RiskEvaluationService service = new RiskEvaluationService(
            repository, ruleResults, policyClient, bureau, new RuleEvaluator(), new ProviderVariables(CLOCK), CLOCK,
            mock(RiskMetrics.class));

    @BeforeEach
    void setUp() {
        when(policyClient.findActivePolicy())
                .thenReturn(new PolicySnapshot(1L, 60, new BigDecimal("5000.00"), 80, 60));
        when(policyClient.findActiveRules()).thenReturn(rules());
        bureauScore(780);
        when(repository.save(any(RiskEvaluation.class))).thenAnswer(invocation -> {
            RiskEvaluation evaluation = invocation.getArgument(0);
            evaluation.setId(7L);
            return evaluation;
        });
        when(ruleResults.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    /** Mismas reglas que las migraciones 012 y 013 de policies-service, con GR7 incluido. */
    static PolicyRulesSnapshot rules() {
        List<PolicyRulesSnapshot.RiskGroupBand> groups = List.of(
                new PolicyRulesSnapshot.RiskGroupBand("GR0", "Sin historial", 0, 0, "HIGH", "MANUAL_REVIEW"),
                new PolicyRulesSnapshot.RiskGroupBand("GR7", "Crítico", 1, 300, "HIGH", "MANUAL_REVIEW"),
                new PolicyRulesSnapshot.RiskGroupBand("GR6", "Muy alto", 301, 400, "HIGH", "MANUAL_REVIEW"),
                new PolicyRulesSnapshot.RiskGroupBand("GR5", "Alto", 401, 500, "HIGH", "MANUAL_REVIEW"),
                new PolicyRulesSnapshot.RiskGroupBand("GR4", "Medio", 501, 600, "HIGH", "MANUAL_REVIEW"),
                new PolicyRulesSnapshot.RiskGroupBand("GR3", "Moderado", 601, 720, "MEDIUM", "STANDARD_FLOW"),
                new PolicyRulesSnapshot.RiskGroupBand("GR2", "Bajo", 721, 850, "LOW", "STANDARD_FLOW"),
                new PolicyRulesSnapshot.RiskGroupBand("GR1", "Muy bajo", 851, 999, "LOW", "STANDARD_FLOW"));
        PolicyRulesSnapshot.Rule age = new PolicyRulesSnapshot.Rule("AGE_MIN_18", "Edad mínima",
                "Debe tener 18 años", "RETURN_FOR_CORRECTION", List.of(
                        text("CLIENT_TYPE", "EQ", "PERSONA_NATURAL"),
                        number("APPLICANT_AGE", "LT", "18", null)));
        PolicyRulesSnapshot.Rule income = new PolicyRulesSnapshot.Rule("GR_LOW_INCOME", "Grupo con ingreso bajo",
                "Ingreso bajo", "RETURN_FOR_CORRECTION", List.of(
                        text("RISK_GROUP", "IN", "GR0,GR4,GR5,GR6,GR7"),
                        number("MONTHLY_INCOME", "LT", MINIMUM_WAGE, "MINIMUM_WAGE_BASE")));
        return new PolicyRulesSnapshot(1L, 4, groups, List.of(age, income));
    }

    @Test
    void manualEvaluationStoresTrimmedReasonWithoutScore() {
        RiskEvaluationResponse response = service.register(
                new RiskEvaluationRequest(9L, "MANUAL_REVIEW", "  Soportes de ingreso ilegibles  "), "analista");

        assertNull(response.score(), "la evaluación manual ya no captura puntaje");
        assertEquals("MANUAL_REVIEW", response.result());
        assertEquals("Soportes de ingreso ilegibles", response.manualReason());
    }

    @Test
    void cleanApplicantKeepsScoreResultAndStoresContext() {
        RiskEvaluationResponse response = service.evaluate(request(LocalDate.of(1990, 5, 17), "3000000", "3000.00"));

        assertNull(response.score(), "ya no hay puntaje interno");
        assertEquals("APPROVED", response.result());
        assertEquals("LOW", response.riskLevel());
        assertEquals("GR2", response.riskGroup());
        assertEquals(780, response.bureauScore());
        assertEquals("SIMULATED", response.bureauSource());
        assertEquals(4, response.policyRevision());
        assertTrue(response.failedRules().isEmpty());
        RiskEvaluation saved = savedEvaluation();
        assertEquals(36, saved.getApplicantAge());
        assertEquals(1L, saved.getPolicyId());
        assertEquals(Instant.parse("2026-12-05T15:00:00Z"), saved.getEvaluatedAt());
    }

    @Test
    void ageRuleUsesExactBirthdayBoundary() {
        // Cumple 18 el 2026-12-06: todavía tiene 17.
        RiskEvaluationResponse seventeen = service.evaluate(request(LocalDate.of(2008, 12, 6), "3000000", "3000.00"));
        assertEquals("RETURN_FOR_CORRECTION", seventeen.result());
        assertEquals("AGE_MIN_18", seventeen.failedRules().getFirst().code());

        // Cumplió 18 el 2026-12-05.
        RiskEvaluationResponse eighteen = service.evaluate(
                new EvaluateRiskRequest(11L, "STANDARD", new BigDecimal("3000.00"), 12, 1, 1L, "DOC-1",
                        "PERSONA_NATURAL", LocalDate.of(2008, 12, 5), new BigDecimal("3000000")));
        assertTrue(eighteen.failedRules().isEmpty());
    }

    @Test
    void legalEntityIsNotSubjectToAgeRule() {
        RiskEvaluationResponse response = service.evaluate(new EvaluateRiskRequest(
                10L, "PYME", new BigDecimal("3000.00"), 12, 1, 1L, "900123456",
                "PERSONA_JURIDICA", null, new BigDecimal("9000000")));

        assertTrue(response.failedRules().isEmpty());
        assertNull(savedEvaluation().getApplicantAge());
    }

    @Test
    void lowIncomeRuleFiresForEachListedGroupBelowMinimumWage() {
        int[] scoresInListedGroups = {0, 150, 350, 450, 550};
        for (int score : scoresInListedGroups) {
            bureauScore(score);
            RiskEvaluationResponse response = service.evaluate(
                    request(LocalDate.of(1990, 5, 17), "1750904.99", "3000.00"));
            assertEquals("RETURN_FOR_CORRECTION", response.result(), "score " + score);
            assertEquals("GR_LOW_INCOME", response.failedRules().getFirst().code());
        }
    }

    @Test
    void lowIncomeRuleDoesNotFireAtMinimumWageOrForOtherGroups() {
        bureauScore(450);
        assertTrue(service.evaluate(request(LocalDate.of(1990, 5, 17), MINIMUM_WAGE, "3000.00"))
                .failedRules().isEmpty());

        for (int score : new int[] {650, 780, 900}) {
            bureauScore(score);
            assertTrue(service.evaluate(request(LocalDate.of(1990, 5, 17), "1000000", "3000.00"))
                    .failedRules().isEmpty(), "score " + score);
        }
    }

    @Test
    void storesFixedCopyOfEveryConditionOfFiredRules() {
        bureauScore(250);
        service.evaluate(request(LocalDate.of(1990, 5, 17), "1000000", "3000.00"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<RiskEvaluationRuleResult>> captor = ArgumentCaptor.forClass(List.class);
        verify(ruleResults).saveAll(captor.capture());
        List<RiskEvaluationRuleResult> saved = captor.getValue();
        assertEquals(2, saved.size());
        assertEquals("RISK_GROUP", saved.get(0).getVariableCode());
        assertEquals("GR7", saved.get(0).getActualValue());
        assertEquals("MONTHLY_INCOME", saved.get(1).getVariableCode());
        assertEquals("1000000", saved.get(1).getActualValue());
        assertEquals(MINIMUM_WAGE, saved.get(1).getThreshold());
        assertEquals("MINIMUM_WAGE_BASE", saved.get(1).getReferenceCode());
        assertEquals(7L, saved.get(1).getEvaluationId());
        assertEquals(1, saved.get(1).getPosition());
    }

    @Test
    void standardFlowGroupAboveAutoApproveCapGoesToManualReview() {
        RiskEvaluationResponse response = service.evaluate(
                request(LocalDate.of(1990, 5, 17), "3000000", "8000.00"));

        assertEquals("MANUAL_REVIEW", response.result());
        assertEquals("LOW", response.riskLevel());
    }

    @Test
    void groupDecisionDrivesResultAndLevelWithoutInternalScore() {
        bureauScore(450);
        RiskEvaluationResponse highRisk = service.evaluate(request(LocalDate.of(1990, 5, 17), "3000000", "3000.00"));
        assertEquals("GR5", highRisk.riskGroup());
        assertEquals("MANUAL_REVIEW", highRisk.result());
        assertEquals("HIGH", highRisk.riskLevel());

        PolicySnapshot policy = new PolicySnapshot(1L, 60, new BigDecimal("5000.00"), 80, 60);
        assertEquals("REJECTED", RiskEvaluationService.decisionFor(
                new PolicyRulesSnapshot.RiskGroupBand("GR7", "Crítico", 1, 300, "HIGH", "REJECT"),
                new BigDecimal("100.00"), policy));
        assertEquals("MANUAL_REVIEW", RiskEvaluationService.decisionFor(null, new BigDecimal("100.00"), policy));
    }

    @Test
    void reusesSameAttemptOnlyWithSameInputsAndUsesNewKeyPerAttempt() {
        EvaluateRiskRequest first = request(LocalDate.of(1990, 5, 17), "3000000", "3000.00");
        service.evaluate(first);
        RiskEvaluation stored = savedEvaluation();
        assertEquals("CREDIT:10", stored.getEvaluationKey());
        when(repository.findByEvaluationKey("CREDIT:10")).thenReturn(Optional.of(stored));
        when(ruleResults.findAllByEvaluationIdOrderByPositionAsc(7L)).thenReturn(List.of());

        assertEquals(7L, service.evaluate(request(LocalDate.of(1990, 5, 17), "3000000.00", "3000")).id());
        assertThrows(IllegalStateException.class,
                () -> service.evaluate(request(LocalDate.of(1990, 5, 17), "5000000", "3000.00")));

        service.evaluate(new EvaluateRiskRequest(10L, "STANDARD", new BigDecimal("3000.00"), 12, 2, 1L,
                "DOC-1", "PERSONA_NATURAL", LocalDate.of(1990, 5, 17), new BigDecimal("5000000")));
        ArgumentCaptor<RiskEvaluation> captor = ArgumentCaptor.forClass(RiskEvaluation.class);
        verify(repository, times(2)).save(captor.capture());
        assertEquals("CREDIT:10:2", captor.getValue().getEvaluationKey());
    }

    @Test
    void refusesToReuseLegacyEvaluationWithoutInputHash() {
        RiskEvaluation legacy = new RiskEvaluation();
        legacy.setId(9L);
        when(repository.findByEvaluationKey("CREDIT:10")).thenReturn(Optional.of(legacy));

        assertThrows(IllegalStateException.class,
                () -> service.evaluate(request(LocalDate.of(1990, 5, 17), "3000000", "3000.00")));
        verify(repository, never()).save(any(RiskEvaluation.class));
        verifyNoInteractions(bureau);
    }

    @Test
    void returnsPreRulesEvaluationInsteadOfConflictOnRetry() {
        RiskEvaluation preRules = new RiskEvaluation();
        preRules.setId(12L);
        preRules.setCreditRequestId(10L);
        preRules.setScore(80);
        preRules.setResult("APPROVED");
        preRules.setEvaluationKey("CREDIT:10");
        preRules.setInputHash("hash-con-formato-anterior");
        when(repository.findByEvaluationKey("CREDIT:10")).thenReturn(Optional.of(preRules));
        when(ruleResults.findAllByEvaluationIdOrderByPositionAsc(12L)).thenReturn(List.of());

        RiskEvaluationResponse response = service.evaluate(
                request(LocalDate.of(1990, 5, 17), "3000000", "3000.00"));

        assertEquals(12L, response.id());
        assertEquals("APPROVED", response.result());
        verify(repository, never()).save(any(RiskEvaluation.class));
        verifyNoInteractions(bureau);
    }

    @Test
    void registersManualEvaluationWithAnalystFromToken() {
        RiskEvaluationResponse response = service.register(
                new RiskEvaluationRequest(11L, "MANUAL_REVIEW", "Requiere verificar referencias laborales"), "analista-jwt");

        assertEquals("analista-jwt", savedEvaluation().getAnalystName());
        assertEquals("Requiere verificar referencias laborales", response.manualReason());
    }

    @Test
    void correctionRuleWinsOverGroupRejectAndManualReviewRule() {
        PolicyRulesSnapshot.Rule manual = new PolicyRulesSnapshot.Rule("BIG_AMOUNT", "Monto alto", "Revisar",
                "MANUAL_REVIEW", List.of(number("REQUESTED_AMOUNT", "GT", "4000", null)));
        PolicyRulesSnapshot.Rule approvalOnly = new PolicyRulesSnapshot.Rule("APPROVAL_RULE", "Etapa", "m",
                "BLOCK", List.of(number("REQUESTED_AMOUNT", "GT", "1", null)), "APPROVAL", null);
        PolicyRulesSnapshot base = rules();
        List<PolicyRulesSnapshot.Rule> all = new java.util.ArrayList<>(base.rules());
        all.add(manual);
        all.add(approvalOnly);
        when(policyClient.findActiveRules()).thenReturn(
                new PolicyRulesSnapshot(1L, 4, base.riskGroups(), all, List.of()));

        // GR2 (aprobación estándar) + regla de revisión manual: va a revisión manual.
        RiskEvaluationResponse manualReview = service.evaluate(
                request(LocalDate.of(1990, 5, 17), "3000000", "4500.00"));
        assertEquals("MANUAL_REVIEW", manualReview.result());
        assertEquals(List.of("BIG_AMOUNT"), manualReview.failedRules().stream().map(rule -> rule.code()).toList(),
                "las reglas de aprobación no se evalúan en el análisis");
        assertEquals("MANUAL_REVIEW", manualReview.failedRules().getFirst().action());

        // Menor de edad + revisión manual: la corrección prevalece.
        RiskEvaluationResponse corrected = service.evaluate(new EvaluateRiskRequest(11L, "STANDARD",
                new BigDecimal("4500.00"), 12, 1, 1L, "DOC-1", "PERSONA_NATURAL",
                LocalDate.of(2010, 1, 1), new BigDecimal("3000000")));
        assertEquals("RETURN_FOR_CORRECTION", corrected.result());
    }

    @Test
    void groupRejectWinsOverManualReviewRule() {
        PolicyRulesSnapshot.RiskGroupBand reject = new PolicyRulesSnapshot.RiskGroupBand(
                "GR9", "Rechazo", 0, 999, "HIGH", "REJECT");
        PolicyRulesSnapshot.Rule manual = new PolicyRulesSnapshot.Rule("BIG_AMOUNT", "Monto alto", "Revisar",
                "MANUAL_REVIEW", List.of(number("REQUESTED_AMOUNT", "GT", "1", null)));

        assertEquals("REJECTED", RiskEvaluationService.analysisResult(
                List.of(new RuleEvaluator.FiredRule(manual, List.of())), reject, BigDecimal.TEN,
                new PolicySnapshot(1L, 60, new BigDecimal("5000.00"), 80, 60)));
    }

    private void bureauScore(int score) {
        when(bureau.fetch(anyString())).thenReturn(
                new BureauReport(score, BureauReport.SIMULATED, Instant.parse("2026-12-05T15:00:00Z")));
    }

    private RiskEvaluation savedEvaluation() {
        ArgumentCaptor<RiskEvaluation> captor = ArgumentCaptor.forClass(RiskEvaluation.class);
        verify(repository, org.mockito.Mockito.atLeastOnce()).save(captor.capture());
        return captor.getValue();
    }

    private static EvaluateRiskRequest request(LocalDate birthDate, String income, String amount) {
        return new EvaluateRiskRequest(10L, "STANDARD", new BigDecimal(amount), 12, 1, 1L, "DOC-1",
                "PERSONA_NATURAL", birthDate, new BigDecimal(income));
    }

    private static PolicyRulesSnapshot.Condition text(String variable, String operator, String value) {
        return new PolicyRulesSnapshot.Condition(variable, variable, "TEXT", operator, value, null, null, null, null);
    }

    private static PolicyRulesSnapshot.Condition number(
            String variable, String operator, String value, String reference) {
        return new PolicyRulesSnapshot.Condition(variable, variable, "NUMBER", operator, value, reference,
                reference == null ? null : 2026,
                reference == null ? null : new BigDecimal(MINIMUM_WAGE),
                reference == null ? null : BigDecimal.ONE);
    }
}
