package com.fredy.risks_service.client;

import java.math.BigDecimal;

public record PolicySnapshot(
        Long id,
        Integer minScore,
        BigDecimal maxAmountAutoApprove,
        Integer lowRiskMinScore,
        Integer mediumRiskMinScore) {
}
