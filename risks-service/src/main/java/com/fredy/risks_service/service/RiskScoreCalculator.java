package com.fredy.risks_service.service;

import com.fredy.risks_service.client.PolicySnapshot;
import com.fredy.risks_service.dto.EvaluateRiskRequest;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class RiskScoreCalculator {

    public int calculate(EvaluateRiskRequest request, PolicySnapshot policy) {
        int score = switch (normalize(request.clientSegment())) {
            case "VIP" -> 90;
            case "PREMIUM" -> 80;
            case "STANDARD" -> 70;
            default -> 60;
        };

        BigDecimal max = policy.maxAmountAutoApprove();
        if (request.requestedAmount().compareTo(max.multiply(BigDecimal.valueOf(2))) > 0) {
            score -= 25;
        } else if (request.requestedAmount().compareTo(max) > 0) {
            score -= 15;
        } else if (request.requestedAmount().compareTo(max.multiply(new BigDecimal("0.75"))) > 0) {
            score -= 5;
        }

        if (request.termMonths() > 60) {
            score -= 15;
        } else if (request.termMonths() > 36) {
            score -= 5;
        }

        return Math.max(0, Math.min(100, score));
    }

    public String riskLevel(int score, PolicySnapshot policy) {
        int low = policy.lowRiskMinScore() == null ? 80 : policy.lowRiskMinScore();
        int medium = policy.mediumRiskMinScore() == null ? 60 : policy.mediumRiskMinScore();
        if (score >= low) {
            return "LOW";
        }
        if (score >= medium) {
            return "MEDIUM";
        }
        return "HIGH";
    }

    public String result(int score, BigDecimal amount, PolicySnapshot policy) {
        if (score < policy.minScore()) {
            return "REJECTED";
        }
        if (amount.compareTo(policy.maxAmountAutoApprove()) <= 0) {
            return "APPROVED";
        }
        return "MANUAL_REVIEW";
    }

    private String normalize(String segment) {
        return segment == null ? "" : segment.trim().toUpperCase();
    }
}
