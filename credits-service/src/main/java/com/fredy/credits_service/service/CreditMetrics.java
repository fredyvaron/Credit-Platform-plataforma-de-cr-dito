package com.fredy.credits_service.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

/** Contadores de negocio del ciclo de vida de una solicitud de crédito. */
@Component
public class CreditMetrics {

    private final Counter created;
    private final Counter approved;
    private final Counter rejected;
    private final Counter disbursed;

    public CreditMetrics(MeterRegistry registry) {
        this.created = Counter.builder("credits.requests.created")
                .description("Solicitudes de crédito creadas")
                .register(registry);
        this.approved = Counter.builder("credits.requests.approved")
                .description("Solicitudes de crédito aprobadas")
                .register(registry);
        this.rejected = Counter.builder("credits.requests.rejected")
                .description("Solicitudes de crédito rechazadas")
                .register(registry);
        this.disbursed = Counter.builder("credits.requests.disbursed")
                .description("Solicitudes de crédito desembolsadas")
                .register(registry);
    }

    public void created() {
        created.increment();
    }

    public void approved() {
        approved.increment();
    }

    public void rejected() {
        rejected.increment();
    }

    public void disbursed() {
        disbursed.increment();
    }
}
