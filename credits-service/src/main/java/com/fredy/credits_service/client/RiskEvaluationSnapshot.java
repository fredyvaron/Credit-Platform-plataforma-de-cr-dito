package com.fredy.credits_service.client;

public record RiskEvaluationSnapshot(
        Long id,
        Integer score,
        String result,
        String riskLevel) {
}
