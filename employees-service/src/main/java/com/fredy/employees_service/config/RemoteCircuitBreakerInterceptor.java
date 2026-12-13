package com.fredy.employees_service.config;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cortacircuitos para llamadas HTTP salientes, uno por host remoto.
 * Los errores 5xx y de red cuentan como fallo; los 4xx no abren el circuito.
 */
@Component
public class RemoteCircuitBreakerInterceptor implements ClientHttpRequestInterceptor {
    private final Map<String, CircuitBreaker> breakers = new ConcurrentHashMap<>();

    @Override
    public ClientHttpResponse intercept(
            HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {
        String host = request.getURI().getHost();
        final String targetHost = (host == null || host.isBlank()) ? "unknown" : host;
        CircuitBreaker breaker = breakers.computeIfAbsent(targetHost, this::newBreaker);
        try {
            return breaker.executeCallable(() -> {
                ClientHttpResponse response = execution.execute(request, body);
                if (response.getStatusCode().is5xxServerError()) {
                    int status = response.getStatusCode().value();
                    response.close();
                    throw new IOException("Respuesta " + status + " de " + targetHost);
                }
                return response;
            });
        } catch (CallNotPermittedException exception) {
            throw new IOException("Circuito abierto para " + targetHost, exception);
        } catch (IOException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IOException("Fallo al llamar a " + targetHost, exception);
        }
    }

    private CircuitBreaker newBreaker(String host) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .permittedNumberOfCallsInHalfOpenState(3)
                .build();
        return CircuitBreaker.of("remote-" + host, config);
    }
}
