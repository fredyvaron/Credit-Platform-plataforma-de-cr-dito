package com.fredy.credits_service.client;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Datos que credits-service envía a risks-service; los del cliente provienen de clients-service. */
public record RiskEvaluationInput(
        Long creditRequestId,
        int attempt,
        Long clientId,
        String clientSegment,
        String documentNumber,
        String clientType,
        LocalDate birthDate,
        BigDecimal requestedAmount,
        Integer termMonths,
        BigDecimal monthlyIncome) {
}
