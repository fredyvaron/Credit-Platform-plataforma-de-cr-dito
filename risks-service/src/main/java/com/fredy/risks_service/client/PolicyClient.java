package com.fredy.risks_service.client;

import com.fredy.risks_service.exception.RemoteServiceException;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class PolicyClient {
    private static final String INTERNAL_TOKEN_HEADER = "X-Internal-Service-Token";

    private final RestClient restClient;

    public PolicyClient(
            RestClient.Builder builder,
            @Value("${app.services.policies-url}") String policiesUrl,
            @Value("${app.internal.token}") String internalServiceToken) {
        this.restClient = builder
                .baseUrl(policiesUrl)
                .requestInterceptor((request, body, execution) -> {
                    String correlationId = MDC.get("correlationId");
                    if (correlationId != null) {
                        request.getHeaders().set("X-Correlation-Id", correlationId);
                    }
                    request.getHeaders().set(INTERNAL_TOKEN_HEADER, internalServiceToken);
                    return execution.execute(request, body);
                })
                .build();
    }

    public PolicySnapshot findActivePolicy() {
        try {
            return restClient.get()
                    .uri("/api/policies/active")
                    .retrieve()
                    .body(PolicySnapshot.class);
        } catch (HttpClientErrorException.NotFound exception) {
            throw new RemoteServiceException(
                    HttpStatus.SERVICE_UNAVAILABLE, "No hay una política de riesgo vigente");
        } catch (RestClientException exception) {
            throw new RemoteServiceException(
                    HttpStatus.BAD_GATEWAY, "No se pudo consultar policies-service");
        }
    }
}
