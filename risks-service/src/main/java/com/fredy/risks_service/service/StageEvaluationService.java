package com.fredy.risks_service.service;

import com.fredy.risks_service.client.PolicyClient;
import com.fredy.risks_service.client.PolicyRulesSnapshot;
import com.fredy.risks_service.dto.StageEvaluationRequest;
import com.fredy.risks_service.dto.StageEvaluationResponse;
import com.fredy.risks_service.entity.RiskEvaluation;
import com.fredy.risks_service.entity.StageEvaluation;
import com.fredy.risks_service.entity.StageEvaluationResult;
import com.fredy.risks_service.repository.RiskEvaluationRepository;
import com.fredy.risks_service.repository.StageEvaluationRepository;
import com.fredy.risks_service.repository.StageEvaluationResultRepository;
import com.fredy.risks_service.service.policy.ProviderVariables;
import com.fredy.risks_service.service.policy.RuleEvaluator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Reglas de aprobación y desembolso. Se evalúan con la política vigente en el momento de la acción;
 * grupo de riesgo y score de buró salen de la última evaluación de análisis (no se vuelve a
 * consultar el buró). Cada evaluación queda guardada como copia fija.
 */
@Service
public class StageEvaluationService {
    public static final String PASS = "PASS";
    public static final String BLOCK = "BLOCK";
    public static final String REQUIRE_ROLE = "REQUIRE_ROLE";

    private final StageEvaluationRepository repository;
    private final StageEvaluationResultRepository results;
    private final RiskEvaluationRepository analysisEvaluations;
    private final PolicyClient policyClient;
    private final RuleEvaluator ruleEvaluator;
    private final ProviderVariables providers;
    private final Clock clock;

    public StageEvaluationService(
            StageEvaluationRepository repository,
            StageEvaluationResultRepository results,
            RiskEvaluationRepository analysisEvaluations,
            PolicyClient policyClient,
            RuleEvaluator ruleEvaluator,
            ProviderVariables providers,
            Clock clock) {
        this.repository = repository;
        this.results = results;
        this.analysisEvaluations = analysisEvaluations;
        this.policyClient = policyClient;
        this.ruleEvaluator = ruleEvaluator;
        this.providers = providers;
        this.clock = clock;
    }

    @Transactional
    public StageEvaluationResponse evaluate(StageEvaluationRequest request) {
        PolicyRulesSnapshot rules = policyClient.findActiveRules();
        RiskEvaluation analysis = analysisEvaluations
                .findFirstByCreditRequestIdAndEvaluationKeyIsNotNullOrderByIdDesc(request.creditRequestId())
                .orElse(null);
        String riskGroup = analysis == null ? null : analysis.getRiskGroup();
        Integer bureauScore = analysis == null ? null : analysis.getBureauScore();

        Map<String, String> facts = new LinkedHashMap<>();
        facts.put("CLIENT_TYPE", request.clientType());
        providers.put(facts, providers.applicantAge(request.clientType(), request.birthDate()), riskGroup, bureauScore);
        facts.put("REQUESTED_AMOUNT", plain(request.requestedAmount()));
        facts.put("TERM_MONTHS", request.termMonths().toString());
        facts.put("MONTHLY_INCOME", plain(request.monthlyIncome()));
        facts.put("OTHER_MONTHLY_OBLIGATIONS", plain(request.otherMonthlyObligations()));
        facts.put("PAYMENT_TO_INCOME_RATIO", plain(request.paymentToIncomeRatio()));
        facts.put("DEBT_TO_INCOME_RATIO", plain(request.debtToIncomeRatio()));
        facts.put("INCOME_PROOF_DOCUMENTS",
                request.incomeProofDocuments() == null ? null : request.incomeProofDocuments().toString());
        List<RuleEvaluator.FiredRule> fired = ruleEvaluator.evaluate(
                rules.rulesFor(request.stage()), ruleEvaluator.withDerived(facts, rules.derived()));

        StageEvaluation evaluation = new StageEvaluation();
        evaluation.setCreditRequestId(request.creditRequestId());
        evaluation.setStage(request.stage());
        Set<String> roles = fired.stream()
                .filter(rule -> REQUIRE_ROLE.equals(rule.rule().action()))
                .map(rule -> rule.rule().requiredRole())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        boolean blocked = fired.stream().anyMatch(rule -> !REQUIRE_ROLE.equals(rule.rule().action()));
        evaluation.setOutcome(blocked ? BLOCK : roles.isEmpty() ? PASS : REQUIRE_ROLE);
        evaluation.setRequiredRoles(blocked || roles.isEmpty() ? null : String.join(",", roles));
        evaluation.setPolicyId(rules.policyId());
        evaluation.setPolicyRevision(rules.revision());
        evaluation.setRiskGroup(riskGroup);
        evaluation.setBureauScore(bureauScore);
        evaluation.setRequestedBy(request.requestedBy());
        evaluation.setRequestedRole(request.requestedRole());
        evaluation.setEvaluatedAt(Instant.now(clock));
        StageEvaluation saved = repository.save(evaluation);
        return StageEvaluationResponse.from(saved, results.saveAll(snapshot(saved.getId(), fired)));
    }

    @Transactional(readOnly = true)
    public List<StageEvaluationResponse> history(Long creditRequestId) {
        List<StageEvaluation> evaluations = repository.findAllByCreditRequestIdOrderByIdDesc(creditRequestId);
        if (evaluations.isEmpty()) {
            return List.of();
        }
        Map<Long, List<StageEvaluationResult>> byEvaluation = results
                .findAllByStageEvaluationIdInOrderByStageEvaluationIdAscPositionAsc(
                        evaluations.stream().map(StageEvaluation::getId).toList())
                .stream()
                .collect(Collectors.groupingBy(StageEvaluationResult::getStageEvaluationId));
        return evaluations.stream()
                .map(evaluation -> StageEvaluationResponse.from(
                        evaluation, byEvaluation.getOrDefault(evaluation.getId(), List.of())))
                .toList();
    }

    private static List<StageEvaluationResult> snapshot(Long evaluationId, List<RuleEvaluator.FiredRule> fired) {
        List<StageEvaluationResult> snapshot = new ArrayList<>();
        for (RuleEvaluator.FiredRule rule : fired) {
            for (RuleEvaluator.FiredCondition item : rule.conditions()) {
                StageEvaluationResult result = new StageEvaluationResult();
                result.setStageEvaluationId(evaluationId);
                result.setPosition(snapshot.size());
                result.setRuleCode(rule.rule().code());
                result.setRuleName(rule.rule().name());
                result.setRuleMessage(rule.rule().message());
                result.setRuleAction(rule.rule().action());
                result.setRequiredRole(rule.rule().requiredRole());
                result.setVariableCode(item.condition().variableCode());
                result.setVariableLabel(item.condition().variableLabel());
                result.setOperator(item.condition().operator());
                result.setThreshold(item.threshold());
                result.setActualValue(item.actualValue());
                result.setCompareVariableCode(item.condition().compareVariableCode());
                snapshot.add(result);
            }
        }
        return snapshot;
    }

    private static String plain(BigDecimal value) {
        return value == null ? null : value.stripTrailingZeros().toPlainString();
    }
}
