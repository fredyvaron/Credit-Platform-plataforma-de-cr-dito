package com.fredy.credits_service.client;

import com.fredy.credits_service.exception.RemoteServiceException;
import com.fredy.credits_service.exception.ResourceNotFoundException;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class RiskServiceClient {
    private static final String INTERNAL_TOKEN_HEADER = "X-Internal-Service-Token";

    private final RestClient restClient;

    public RiskServiceClient(
            RestClient.Builder builder,
            @Value("${app.services.risks-url}") String risksUrl,
            @Value("${app.internal.token}") String internalServiceToken) {
        this.restClient = builder
                .baseUrl(risksUrl)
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

    public RiskEvaluationSnapshot evaluate(RiskEvaluationInput input) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("creditRequestId", input.creditRequestId());
        body.put("attempt", input.attempt());
        body.put("clientId", input.clientId());
        body.put("clientSegment", input.clientSegment() == null ? "" : input.clientSegment());
        body.put("documentNumber", input.documentNumber());
        body.put("clientType", input.clientType() == null ? "PERSONA_NATURAL" : input.clientType());
        body.put("birthDate", input.birthDate() == null ? null : input.birthDate().toString());
        body.put("requestedAmount", input.requestedAmount());
        body.put("termMonths", input.termMonths());
        body.put("monthlyIncome", input.monthlyIncome());
        try {
            return restClient.post()
                    .uri("/api/risks/evaluate")
                    .body(body)
                    .retrieve()
                    .body(RiskEvaluationSnapshot.class);
        } catch (HttpClientErrorException.Conflict exception) {
            throw new RemoteServiceException(
                    HttpStatus.CONFLICT,
                    "La evaluación de riesgo registrada no coincide con los datos actuales de la solicitud");
        } catch (RestClientException exception) {
            throw new RemoteServiceException(
                    HttpStatus.BAD_GATEWAY, "No se pudo evaluar el riesgo de la solicitud");
        }
    }

    public RiskEvaluationDetail latestDetail(Long creditRequestId) {
        try {
            RiskEvaluationDetail detail = restClient.get()
                    .uri("/api/risks/credit/{id}/evaluation", creditRequestId)
                    .retrieve()
                    .body(RiskEvaluationDetail.class);
            if (detail == null) {
                throw new RemoteServiceException(HttpStatus.BAD_GATEWAY, "Respuesta vacía de risks-service");
            }
            return detail;
        } catch (HttpClientErrorException.NotFound exception) {
            throw new ResourceNotFoundException("La solicitud no tiene evaluación automática de riesgo");
        } catch (RestClientException exception) {
            throw new RemoteServiceException(
                    HttpStatus.BAD_GATEWAY, "No se pudo consultar el detalle de la evaluación de riesgo");
        }
    }

    /** Evalúa las reglas de una etapa (APPROVAL o DISBURSEMENT); risks guarda el resultado. */
    public StageEvaluationResult evaluateStage(Map<String, Object> body) {
        try {
            StageEvaluationResult result = restClient.post()
                    .uri("/api/risks/stage-evaluation")
                    .body(body)
                    .retrieve()
                    .body(StageEvaluationResult.class);
            if (result == null || result.outcome() == null) {
                throw new RemoteServiceException(HttpStatus.BAD_GATEWAY, "Respuesta vacía de risks-service");
            }
            return result;
        } catch (RestClientException exception) {
            throw new RemoteServiceException(
                    HttpStatus.BAD_GATEWAY, "No se pudieron evaluar las reglas de la etapa; intente de nuevo");
        }
    }

    public List<StageEvaluationResult> stageEvaluations(Long creditRequestId) {
        try {
            StageEvaluationResult[] results = restClient.get()
                    .uri("/api/risks/credit/{id}/stage-evaluations", creditRequestId)
                    .retrieve()
                    .body(StageEvaluationResult[].class);
            return results == null ? List.of() : Arrays.asList(results);
        } catch (RestClientException exception) {
            throw new RemoteServiceException(
                    HttpStatus.BAD_GATEWAY, "No se pudo consultar las evaluaciones de etapa");
        }
    }
}
