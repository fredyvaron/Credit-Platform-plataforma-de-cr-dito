package com.fredy.risks_service.config;

import com.fredy.risks_service.client.bureau.BureauClient;
import com.fredy.risks_service.client.bureau.SimulatedBureauClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import java.time.Clock;

@Configuration
public class BureauConfig {
    static final String SIMULATED = "simulated";

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    BureauClient bureauClient(
            @Value("${app.bureau.provider:}") String provider, Environment environment, Clock clock) {
        return create(provider, environment.matchesProfiles("prod", "production"), clock);
    }

    static BureauClient create(String provider, boolean production, Clock clock) {
        if (!SIMULATED.equals(provider)) {
            throw new IllegalStateException(
                    "app.bureau.provider='" + provider + "' no es válido: el único proveedor disponible es 'simulated'");
        }
        if (production) {
            throw new IllegalStateException(
                    "El buró simulado no puede usarse con el perfil de producción");
        }
        return new SimulatedBureauClient(clock);
    }
}
