package com.fredy.risks_service.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

/** Contador de evaluaciones de riesgo, etiquetado por resultado. */
@Component
public class RiskMetrics {

    private final MeterRegistry registry;

    public RiskMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    public void evaluation(String result) {
        Counter.builder("risk.evaluations")
                .description("Evaluaciones de riesgo realizadas")
                .tag("result", result == null ? "UNKNOWN" : result)
                .register(registry)
                .increment();
    }
}
