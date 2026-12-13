package com.fredy.risks_service.controller;

import com.fredy.risks_service.client.PolicyRulesSnapshot;
import com.fredy.risks_service.dto.RuleTestRequest;
import com.fredy.risks_service.dto.RuleTestResponse;
import com.fredy.risks_service.dto.StageEvaluationRequest;
import com.fredy.risks_service.dto.StageEvaluationResponse;
import com.fredy.risks_service.service.StageEvaluationService;
import com.fredy.risks_service.service.policy.RuleEvaluator;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/risks")
public class StageEvaluationController {
    private static final int MAX_TEST_CONDITIONS = 50;

    private final StageEvaluationService service;
    private final RuleEvaluator ruleEvaluator;

    public StageEvaluationController(StageEvaluationService service, RuleEvaluator ruleEvaluator) {
        this.service = service;
        this.ruleEvaluator = ruleEvaluator;
    }

    @PostMapping("/stage-evaluation")
    public StageEvaluationResponse evaluate(@Valid @RequestBody StageEvaluationRequest request) {
        return service.evaluate(request);
    }

    @GetMapping("/credit/{creditRequestId}/stage-evaluations")
    public List<StageEvaluationResponse> history(@PathVariable Long creditRequestId) {
        return service.history(creditRequestId);
    }

    @PostMapping("/rules/test")
    public RuleTestResponse testRule(@Valid @RequestBody RuleTestRequest request) {
        PolicyRulesSnapshot.Rule rule = request.rule();
        if (rule.conditions() == null || rule.conditions().isEmpty()
                || rule.conditions().size() > MAX_TEST_CONDITIONS) {
            throw new IllegalArgumentException("La regla debe tener entre 1 y " + MAX_TEST_CONDITIONS + " condiciones");
        }
        try {
            Map<String, String> facts = ruleEvaluator.withDerived(request.facts(),
                    request.derivedVariables() == null ? List.of() : request.derivedVariables());
            boolean fired = !ruleEvaluator.evaluate(List.of(rule), facts).isEmpty();
            return new RuleTestResponse(fired, facts, ruleEvaluator.explain(rule, facts).stream()
                    .map(check -> new RuleTestResponse.ConditionResult(check.condition().group(),
                            check.condition().variableCode(), check.condition().operator(),
                            check.threshold(), check.actualValue(), check.matched()))
                    .toList());
        } catch (NumberFormatException | ArrayIndexOutOfBoundsException | NullPointerException exception) {
            throw new IllegalArgumentException("La regla de prueba tiene un umbral u operador inválido");
        }
    }
}
