package com.fredy.credits_service.client;

import java.util.List;

public record RiskEvaluationSnapshot(
        Long id,
        Integer score,
        String result,
        String riskLevel,
        List<FailedRule> failedRules,
        Integer bureauScore,
        String riskGroup) {

    public static final String RETURN_FOR_CORRECTION = "RETURN_FOR_CORRECTION";

    public record FailedRule(String code, String name, String message) {
    }

    public RiskEvaluationSnapshot(Long id, Integer score, String result, String riskLevel) {
        this(id, score, result, riskLevel, List.of(), null, null);
    }

    public RiskEvaluationSnapshot(
            Long id, Integer score, String result, String riskLevel, List<FailedRule> failedRules) {
        this(id, score, result, riskLevel, failedRules, null, null);
    }

    public List<FailedRule> failedRules() {
        return failedRules == null ? List.of() : failedRules;
    }
}
