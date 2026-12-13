package com.fredy.risks_service.dto;

import java.math.BigDecimal;
import java.util.List;

public record RiskEvaluationResponse(
        Long id,
        Long creditRequestId,
        Integer score,
        String result,
        String riskLevel,
        Long policyId,
        Integer policyMinScore,
        BigDecimal policyMaxAmountAutoApprove,
        Integer policyRevision,
        String riskGroup,
        Integer bureauScore,
        String bureauSource,
        String manualReason,
        List<FailedRuleResponse> failedRules) {
}
