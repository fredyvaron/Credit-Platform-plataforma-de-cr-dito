package com.fredy.risks_service.service;

import com.fredy.risks_service.client.PolicyClient;
import com.fredy.risks_service.client.PolicySnapshot;
import com.fredy.risks_service.dto.EvaluateRiskRequest;
import com.fredy.risks_service.dto.RiskEvaluationRequest;
import com.fredy.risks_service.dto.RiskEvaluationResponse;
import com.fredy.risks_service.entity.RiskEvaluation;
import com.fredy.risks_service.repository.RiskEvaluationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class RiskEvaluationService {
    private final RiskEvaluationRepository repository;
    private final PolicyClient policyClient;
    private final RiskScoreCalculator calculator;

    public RiskEvaluationService(
            RiskEvaluationRepository repository,
            PolicyClient policyClient,
            RiskScoreCalculator calculator) {
        this.repository = repository;
        this.policyClient = policyClient;
        this.calculator = calculator;
    }

    public List<RiskEvaluationResponse> findAll() {
        return repository.findAll().stream().map(this::response).toList();
    }

    @Transactional
    public RiskEvaluationResponse evaluate(EvaluateRiskRequest request) {
        String evaluationKey = "CREDIT:" + request.creditRequestId();
        return repository.findByEvaluationKey(evaluationKey)
                .map(this::response)
                .orElseGet(() -> createAutomaticEvaluation(request, evaluationKey));
    }

    @Transactional
    public RiskEvaluationResponse register(RiskEvaluationRequest request) {
        RiskEvaluation evaluation = new RiskEvaluation();
        evaluation.setCreditRequestId(request.creditRequestId());
        evaluation.setScore(request.score());
        evaluation.setResult(request.result());
        evaluation.setAnalystName(request.analystName());
        return response(repository.save(evaluation));
    }

    private RiskEvaluationResponse createAutomaticEvaluation(
            EvaluateRiskRequest request, String evaluationKey) {
        PolicySnapshot policy = policyClient.findActivePolicy();
        int score = calculator.calculate(request, policy);
        String result = calculator.result(score, request.requestedAmount(), policy);
        String riskLevel = calculator.riskLevel(score, policy);

        RiskEvaluation evaluation = new RiskEvaluation();
        evaluation.setCreditRequestId(request.creditRequestId());
        evaluation.setScore(score);
        evaluation.setResult(result);
        evaluation.setRiskLevel(riskLevel);
        evaluation.setAnalystName("SYSTEM");
        evaluation.setEvaluationKey(evaluationKey);
        return response(repository.save(evaluation), policy);
    }

    private RiskEvaluationResponse response(RiskEvaluation evaluation) {
        return new RiskEvaluationResponse(
                evaluation.getId(),
                evaluation.getCreditRequestId(),
                evaluation.getScore(),
                evaluation.getResult(),
                evaluation.getRiskLevel(),
                null,
                null,
                null);
    }

    private RiskEvaluationResponse response(RiskEvaluation evaluation, PolicySnapshot policy) {
        return new RiskEvaluationResponse(
                evaluation.getId(),
                evaluation.getCreditRequestId(),
                evaluation.getScore(),
                evaluation.getResult(),
                evaluation.getRiskLevel(),
                policy.id(),
                policy.minScore(),
                policy.maxAmountAutoApprove());
    }
}
