package com.fredy.risks_service.service;

import com.fredy.risks_service.client.PolicyClient;
import com.fredy.risks_service.client.PolicyRulesSnapshot;
import com.fredy.risks_service.client.PolicySnapshot;
import com.fredy.risks_service.client.bureau.BureauClient;
import com.fredy.risks_service.client.bureau.BureauReport;
import com.fredy.risks_service.dto.EvaluateRiskRequest;
import com.fredy.risks_service.dto.FailedRuleResponse;
import com.fredy.risks_service.dto.RiskEvaluationDetailResponse;
import com.fredy.risks_service.dto.RiskEvaluationRequest;
import com.fredy.risks_service.dto.RiskEvaluationResponse;
import com.fredy.risks_service.entity.RiskEvaluation;
import com.fredy.risks_service.entity.RiskEvaluationRuleResult;
import com.fredy.risks_service.exception.RemoteServiceException;
import com.fredy.risks_service.repository.RiskEvaluationRepository;
import com.fredy.risks_service.repository.RiskEvaluationRuleResultRepository;
import com.fredy.risks_service.service.policy.ProviderVariables;
import com.fredy.risks_service.service.policy.RuleEvaluator;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class RiskEvaluationService {
    public static final String RETURN_FOR_CORRECTION = "RETURN_FOR_CORRECTION";
    public static final String MANUAL_REVIEW = "MANUAL_REVIEW";

    private final RiskEvaluationRepository repository;
    private final RiskEvaluationRuleResultRepository ruleResults;
    private final PolicyClient policyClient;
    private final BureauClient bureauClient;
    private final RuleEvaluator ruleEvaluator;
    private final ProviderVariables providers;
    private final Clock clock;
    private final RiskMetrics metrics;

    public RiskEvaluationService(
            RiskEvaluationRepository repository,
            RiskEvaluationRuleResultRepository ruleResults,
            PolicyClient policyClient,
            BureauClient bureauClient,
            RuleEvaluator ruleEvaluator,
            ProviderVariables providers,
            Clock clock,
            RiskMetrics metrics) {
        this.repository = repository;
        this.ruleResults = ruleResults;
        this.policyClient = policyClient;
        this.bureauClient = bureauClient;
        this.ruleEvaluator = ruleEvaluator;
        this.providers = providers;
        this.clock = clock;
        this.metrics = metrics;
    }

    /** Listado general: no carga el detalle de reglas (failedRules viene null). */
    public List<RiskEvaluationResponse> findAll() {
        return repository.findAll().stream().map(evaluation -> response(evaluation, null, null)).toList();
    }

    @Transactional(readOnly = true)
    public RiskEvaluationDetailResponse latestDetail(Long creditRequestId) {
        RiskEvaluation evaluation = repository
                .findFirstByCreditRequestIdAndEvaluationKeyIsNotNullOrderByIdDesc(creditRequestId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "La solicitud no tiene evaluación automática"));
        return RiskEvaluationDetailResponse.from(
                evaluation, ruleResults.findAllByEvaluationIdOrderByPositionAsc(evaluation.getId()));
    }

    /**
     * Cada intento de evaluación de un crédito tiene su propia clave. Repetir un intento con los
     * mismos datos devuelve la evaluación guardada; con datos distintos responde 409.
     */
    @Transactional
    public RiskEvaluationResponse evaluate(EvaluateRiskRequest request) {
        String evaluationKey = evaluationKey(request);
        String inputHash = inputHash(request);
        RiskEvaluationResponse result = repository.findByEvaluationKey(evaluationKey)
                .map(existing -> {
                    // Evaluación previa a las reglas de política (hash con el formato anterior):
                    // la decisión ya tomada se respeta para no dejar la solicitud bloqueada.
                    boolean preRulesEvaluation = existing.getInputHash() != null
                            && existing.getPolicyRevision() == null;
                    if (!preRulesEvaluation && !inputHash.equals(existing.getInputHash())) {
                        throw new IllegalStateException(
                                "La solicitud " + request.creditRequestId()
                                        + " ya tiene una evaluación con datos distintos");
                    }
                    return response(existing, null, failedRules(
                            ruleResults.findAllByEvaluationIdOrderByPositionAsc(existing.getId())));
                })
                .orElseGet(() -> createAutomaticEvaluation(request, evaluationKey, inputHash));
        metrics.evaluation(result.result());
        return result;
    }

    @Transactional
    public RiskEvaluationResponse register(RiskEvaluationRequest request, String analystName) {
        RiskEvaluation evaluation = new RiskEvaluation();
        evaluation.setCreditRequestId(request.creditRequestId());
        evaluation.setResult(request.result());
        evaluation.setManualReason(request.reason().trim());
        evaluation.setAnalystName(analystName);
        evaluation.setEvaluatedAt(Instant.now(clock));
        RiskEvaluationResponse response = response(repository.save(evaluation), null, null);
        metrics.evaluation(response.result());
        return response;
    }

    private RiskEvaluationResponse createAutomaticEvaluation(
            EvaluateRiskRequest request, String evaluationKey, String inputHash) {
        PolicySnapshot policy = policyClient.findActivePolicy();
        PolicyRulesSnapshot rules = policyClient.findActiveRules();
        if (!Objects.equals(policy.id(), rules.policyId())) {
            throw new RemoteServiceException(HttpStatus.SERVICE_UNAVAILABLE,
                    "La política cambió durante la evaluación; reintente");
        }
        BureauReport bureau = bureauClient.fetch(request.documentNumber());
        PolicyRulesSnapshot.RiskGroupBand band = ProviderVariables.riskGroupFor(bureau.score(), rules.riskGroups());
        String riskGroup = band == null ? null : band.code();
        Integer age = providers.applicantAge(request.clientType(), request.birthDate());

        Map<String, String> facts = new LinkedHashMap<>();
        facts.put("CLIENT_TYPE", request.clientType());
        providers.put(facts, age, riskGroup, bureau.score());
        facts.put("MONTHLY_INCOME", request.monthlyIncome().toPlainString());
        facts.put("REQUESTED_AMOUNT", request.requestedAmount().toPlainString());
        facts.put("TERM_MONTHS", request.termMonths().toString());
        List<RuleEvaluator.FiredRule> fired = ruleEvaluator.evaluate(
                rules.rulesFor(PolicyRulesSnapshot.ANALYSIS), ruleEvaluator.withDerived(facts, rules.derived()));

        // Ya no hay puntaje interno: la decisión y el nivel salen del grupo de riesgo del buró.
        RiskEvaluation evaluation = new RiskEvaluation();
        evaluation.setCreditRequestId(request.creditRequestId());
        evaluation.setScore(null);
        evaluation.setResult(analysisResult(fired, band, request.requestedAmount(), policy));
        evaluation.setRiskLevel(band == null || band.riskLevel() == null ? "HIGH" : band.riskLevel());
        evaluation.setAnalystName("SYSTEM");
        evaluation.setEvaluationKey(evaluationKey);
        evaluation.setInputHash(inputHash);
        evaluation.setPolicyId(rules.policyId());
        evaluation.setPolicyRevision(rules.revision());
        evaluation.setBureauScore(bureau.score());
        evaluation.setBureauSource(bureau.source());
        evaluation.setRiskGroup(riskGroup);
        evaluation.setApplicantAge(age);
        evaluation.setEvaluatedAt(Instant.now(clock));
        RiskEvaluation saved = repository.save(evaluation);

        List<RiskEvaluationRuleResult> results = ruleResults.saveAll(snapshot(saved.getId(), fired));
        return response(saved, policy, failedRules(results));
    }

    /**
     * Precedencia: una regla de corrección devuelve la solicitud (el dato puede estar mal); luego un
     * grupo REJECT rechaza; luego una regla MANUAL_REVIEW manda a revisión; si no, decide el grupo.
     */
    public static String analysisResult(List<RuleEvaluator.FiredRule> fired, PolicyRulesSnapshot.RiskGroupBand band,
                                 BigDecimal amount, PolicySnapshot policy) {
        if (fired.stream().anyMatch(rule -> !MANUAL_REVIEW.equals(rule.rule().action()))) {
            return RETURN_FOR_CORRECTION;
        }
        String groupDecision = decisionFor(band, amount, policy);
        if ("REJECTED".equals(groupDecision) || fired.isEmpty()) {
            return groupDecision;
        }
        return MANUAL_REVIEW;
    }

    /**
     * Decisión automática del grupo. STANDARD_FLOW respeta el tope de aprobación automática de la
     * política; un score sin grupo configurado va a revisión manual, nunca se aprueba solo.
     */
    public static String decisionFor(PolicyRulesSnapshot.RiskGroupBand band, BigDecimal amount, PolicySnapshot policy) {
        if (band == null || band.decision() == null) {
            return "MANUAL_REVIEW";
        }
        return switch (band.decision()) {
            case "REJECT" -> "REJECTED";
            case "STANDARD_FLOW" -> amount.compareTo(policy.maxAmountAutoApprove()) <= 0 ? "APPROVED" : "MANUAL_REVIEW";
            default -> "MANUAL_REVIEW";
        };
    }

    private static List<RiskEvaluationRuleResult> snapshot(Long evaluationId, List<RuleEvaluator.FiredRule> fired) {
        List<RiskEvaluationRuleResult> results = new ArrayList<>();
        for (RuleEvaluator.FiredRule rule : fired) {
            for (RuleEvaluator.FiredCondition item : rule.conditions()) {
                RiskEvaluationRuleResult result = new RiskEvaluationRuleResult();
                result.setEvaluationId(evaluationId);
                result.setPosition(results.size());
                result.setRuleCode(rule.rule().code());
                result.setRuleName(rule.rule().name());
                result.setRuleMessage(rule.rule().message());
                result.setVariableCode(item.condition().variableCode());
                result.setVariableLabel(item.condition().variableLabel());
                result.setOperator(item.condition().operator());
                result.setThreshold(item.threshold());
                result.setRuleAction(rule.rule().action());
                result.setCompareVariableCode(item.condition().compareVariableCode());
                result.setActualValue(item.actualValue());
                result.setReferenceCode(item.condition().referenceCode());
                result.setReferenceYear(item.condition().referenceYear());
                result.setMultiplier(item.condition().multiplier());
                results.add(result);
            }
        }
        return results;
    }

    private static List<FailedRuleResponse> failedRules(List<RiskEvaluationRuleResult> results) {
        Map<String, FailedRuleResponse> rules = new LinkedHashMap<>();
        results.forEach(result -> rules.putIfAbsent(result.getRuleCode(), new FailedRuleResponse(
                result.getRuleCode(), result.getRuleName(), result.getRuleMessage(),
                result.getRuleAction() == null ? RETURN_FOR_CORRECTION : result.getRuleAction())));
        return List.copyOf(rules.values());
    }

    private static String evaluationKey(EvaluateRiskRequest request) {
        String base = "CREDIT:" + request.creditRequestId();
        return request.attempt() == 1 ? base : base + ":" + request.attempt();
    }

    private static String inputHash(EvaluateRiskRequest request) {
        String canonical = String.join("|",
                text(request.clientSegment()),
                request.requestedAmount().stripTrailingZeros().toPlainString(),
                String.valueOf(request.termMonths()),
                String.valueOf(request.clientId()),
                text(request.documentNumber()),
                text(request.clientType()),
                request.birthDate() == null ? "" : request.birthDate().toString(),
                request.monthlyIncome().stripTrailingZeros().toPlainString());
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 no disponible", exception);
        }
    }

    private static String text(String value) {
        return value == null ? "" : value.trim();
    }

    private static RiskEvaluationResponse response(
            RiskEvaluation evaluation, PolicySnapshot policy, List<FailedRuleResponse> failedRules) {
        return new RiskEvaluationResponse(
                evaluation.getId(),
                evaluation.getCreditRequestId(),
                evaluation.getScore(),
                evaluation.getResult(),
                evaluation.getRiskLevel(),
                evaluation.getPolicyId(),
                policy == null ? null : policy.minScore(),
                policy == null ? null : policy.maxAmountAutoApprove(),
                evaluation.getPolicyRevision(),
                evaluation.getRiskGroup(),
                evaluation.getBureauScore(),
                evaluation.getBureauSource(),
                evaluation.getManualReason(),
                failedRules);
    }
}
