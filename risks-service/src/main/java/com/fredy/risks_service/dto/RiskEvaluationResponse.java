package com.fredy.risks_service.dto;

import java.math.BigDecimal;

public record RiskEvaluationResponse(
        Long id,
        Long creditRequestId,
        Integer score,
        String result,
        String riskLevel,
        Long policyId,
        Integer policyMinScore,
        BigDecimal policyMaxAmountAutoApprove) {
}
