package com.fredy.risks_service;

import com.fredy.risks_service.client.PolicyClient;
import com.fredy.risks_service.client.PolicySnapshot;
import com.fredy.risks_service.dto.EvaluateRiskRequest;
import com.fredy.risks_service.dto.RiskEvaluationRequest;
import com.fredy.risks_service.dto.RiskEvaluationResponse;
import com.fredy.risks_service.entity.RiskEvaluation;
import com.fredy.risks_service.repository.RiskEvaluationRepository;
import com.fredy.risks_service.service.RiskEvaluationService;
import com.fredy.risks_service.service.RiskScoreCalculator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RiskEvaluationServiceTest {

    @Mock
    private RiskEvaluationRepository repository;

    @Mock
    private PolicyClient policyClient;

    private final RiskScoreCalculator calculator = new RiskScoreCalculator();

    @Test
    void evaluatesCreditWithinPolicyAsApproved() {
        when(policyClient.findActivePolicy())
                .thenReturn(new PolicySnapshot(1L, 60, new BigDecimal("5000.00"), 80, 60));
        saveWithId(7L);

        RiskEvaluationService service = new RiskEvaluationService(repository, policyClient, calculator);
        RiskEvaluationResponse response = service.evaluate(
                new EvaluateRiskRequest(10L, "STANDARD", new BigDecimal("3000.00"), 12));

        assertEquals(70, response.score());
        assertEquals("APPROVED", response.result());
        assertEquals("MEDIUM", response.riskLevel());
        assertEquals(1L, response.policyId());
        assertEquals(60, response.policyMinScore());
    }

    @Test
    void rejectsCreditWhenScoreIsBelowPolicy() {
        when(policyClient.findActivePolicy())
                .thenReturn(new PolicySnapshot(1L, 60, new BigDecimal("5000.00"), 80, 60));
        saveWithId(7L);

        RiskEvaluationService service = new RiskEvaluationService(repository, policyClient, calculator);
        RiskEvaluationResponse response = service.evaluate(
                new EvaluateRiskRequest(10L, "STANDARD", new BigDecimal("8000.00"), 12));

        assertEquals(55, response.score());
        assertEquals("REJECTED", response.result());
    }

    @Test
    void requiresManualReviewWhenAmountExceedsAutoApproveLimit() {
        when(policyClient.findActivePolicy())
                .thenReturn(new PolicySnapshot(1L, 50, new BigDecimal("5000.00"), 80, 60));
        saveWithId(7L);

        RiskEvaluationService service = new RiskEvaluationService(repository, policyClient, calculator);
        RiskEvaluationResponse response = service.evaluate(
                new EvaluateRiskRequest(10L, "STANDARD", new BigDecimal("8000.00"), 12));

        assertEquals(55, response.score());
        assertEquals("MANUAL_REVIEW", response.result());
    }

    @Test
    void reusesExistingEvaluationForKey() {
        RiskEvaluation existing = new RiskEvaluation();
        existing.setId(9L);
        existing.setCreditRequestId(10L);
        existing.setScore(70);
        existing.setResult("APPROVED");
        existing.setRiskLevel("MEDIUM");
        when(repository.findByEvaluationKey("CREDIT:10"))
                .thenReturn(Optional.of(existing));

        RiskEvaluationService service = new RiskEvaluationService(repository, policyClient, calculator);
        RiskEvaluationResponse first = service.evaluate(
                new EvaluateRiskRequest(10L, "STANDARD", new BigDecimal("3000.00"), 12));
        RiskEvaluationResponse second = service.evaluate(
                new EvaluateRiskRequest(10L, "STANDARD", new BigDecimal("3000.00"), 12));

        assertEquals(9L, first.id());
        assertEquals(9L, second.id());
        assertEquals("MEDIUM", second.riskLevel());
        verify(repository, never()).save(any(RiskEvaluation.class));
        verifyNoInteractions(policyClient);
    }

    @Test
    void registersManualEvaluation() {
        saveWithId(8L);

        RiskEvaluationService service = new RiskEvaluationService(repository, policyClient, calculator);
        RiskEvaluationResponse response = service.register(
                new RiskEvaluationRequest(11L, 75, "MANUAL_REVIEW", "analista"));

        assertEquals(8L, response.id());
        assertEquals(75, response.score());
        assertEquals("MANUAL_REVIEW", response.result());
    }

    private void saveWithId(Long id) {
        when(repository.save(any(RiskEvaluation.class))).thenAnswer(invocation -> {
            RiskEvaluation evaluation = invocation.getArgument(0);
            evaluation.setId(id);
            return evaluation;
        });
    }
}
