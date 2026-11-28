package com.fredy.credits_service.client;

import com.fredy.credits_service.exception.RemoteServiceException;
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
public class ClientDirectoryClient {
    private final RestClient restClient;

    public ClientDirectoryClient(
            RestClient.Builder builder,
            @Value("${app.services.clients-url}") String clientsUrl) {
        this.restClient = builder
                .baseUrl(clientsUrl)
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

    public ClientInfo findById(Long clientId) {
        try {
            return restClient.get()
                    .uri("/api/clients/{id}", clientId)
                    .retrieve()
                    .body(ClientInfo.class);
        } catch (HttpClientErrorException.NotFound exception) {
            throw new RemoteServiceException(HttpStatus.NOT_FOUND, "Cliente no encontrado");
        } catch (RestClientException exception) {
            throw new RemoteServiceException(
                    HttpStatus.BAD_GATEWAY, "No se pudo consultar clients-service");
        }
    }
}
