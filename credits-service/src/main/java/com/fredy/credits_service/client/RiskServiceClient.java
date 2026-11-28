package com.fredy.credits_service.client;

import com.fredy.credits_service.exception.RemoteServiceException;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.util.Map;

@Component
public class RiskServiceClient {
    private final RestClient restClient;

    public RiskServiceClient(
            RestClient.Builder builder,
            @Value("${app.services.risks-url}") String risksUrl) {
        this.restClient = builder
                .baseUrl(risksUrl)
                .requestInterceptor((request, body, execution) -> {
                    String correlationId = MDC.get("correlationId");
                    if (correlationId != null) {
                        request.getHeaders().set("X-Correlation-Id", correlationId);
                    }
                    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
                    if (authentication instanceof JwtAuthenticationToken jwt) {
                        request.getHeaders().setBearerAuth(jwt.getToken().getTokenValue());
                    }
                    return execution.execute(request, body);
                })
                .build();
    }

    public RiskEvaluationSnapshot evaluate(
            Long creditRequestId,
            String clientSegment,
            BigDecimal requestedAmount,
            Integer termMonths) {
        try {
            return restClient.post()
                    .uri("/api/risks/evaluate")
                    .body(Map.of(
                            "creditRequestId", creditRequestId,
                            "clientSegment", clientSegment == null ? "" : clientSegment,
                            "requestedAmount", requestedAmount,
                            "termMonths", termMonths))
                    .retrieve()
                    .body(RiskEvaluationSnapshot.class);
        } catch (RestClientException exception) {
            throw new RemoteServiceException(
                    HttpStatus.BAD_GATEWAY, "No se pudo evaluar el riesgo de la solicitud");
        }
    }
}
