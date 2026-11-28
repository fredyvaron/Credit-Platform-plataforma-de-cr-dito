package com.fredy.credits_service.client;

import com.fredy.credits_service.exception.RemoteServiceException;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.util.Map;

@Component
public class PolicyRuleClient {
    private static final String INTERNAL_TOKEN_HEADER = "X-Internal-Service-Token";

    private final RestClient restClient;

    public PolicyRuleClient(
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

    public PolicyRuleSnapshot resolve(
            BigDecimal amount,
            String officeCode,
            String officeRiskLevel,
            String clientRiskLevel) {
        try {
            PolicyRuleSnapshot rule = restClient.post()
                    .uri("/api/policies/approval-rule")
                    .body(Map.of(
                            "amount", amount,
                            "officeCode", officeCode,
                            "officeRiskLevel", officeRiskLevel,
                            "clientRiskLevel", clientRiskLevel))
                    .retrieve()
                    .body(PolicyRuleSnapshot.class);
            if (rule == null) {
                throw new RemoteServiceException(
                        HttpStatus.BAD_GATEWAY, "Respuesta vacía de policies-service");
            }
            return rule;
        } catch (HttpClientErrorException.Conflict exception) {
            throw new RemoteServiceException(
                    HttpStatus.CONFLICT,
                    "No hay una regla de aprobación aplicable para la solicitud");
        } catch (HttpClientErrorException exception) {
            throw new RemoteServiceException(
                    HttpStatus.BAD_GATEWAY, "policies-service rechazó la consulta de regla");
        } catch (RestClientException exception) {
            throw new RemoteServiceException(
                    HttpStatus.BAD_GATEWAY, "No se pudo consultar policies-service");
        }
    }
}
