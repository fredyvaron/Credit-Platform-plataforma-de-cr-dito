package com.fredy.employees_service.client;

import com.fredy.employees_service.exception.RemoteServiceException;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class OfficeDirectoryClient {
    private final RestClient restClient;

    public OfficeDirectoryClient(
            RestClient.Builder builder,
            @Value("${app.services.offices-url}") String officesUrl) {
        this.restClient = builder
                .baseUrl(officesUrl)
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

    public OfficeInfo findById(Long officeId) {
        try {
            OfficeInfo office = restClient.get()
                    .uri("/api/offices/{id}", officeId)
                    .retrieve()
                    .body(OfficeInfo.class);
            if (office == null) {
                throw new RemoteServiceException(
                        HttpStatus.BAD_GATEWAY, "Respuesta vacía de offices-service");
            }
            return office;
        } catch (HttpClientErrorException.NotFound exception) {
            throw new RemoteServiceException(HttpStatus.BAD_REQUEST, "Oficina no encontrada");
        } catch (RestClientException exception) {
            throw new RemoteServiceException(
                    HttpStatus.BAD_GATEWAY, "No se pudo consultar offices-service");
        }
    }
}
