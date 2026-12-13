package com.fredy.auth_service.client;

import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Component
public class EmployeeDirectoryClient {
    private static final String INTERNAL_TOKEN_HEADER = "X-Internal-Service-Token";

    private final RestClient restClient;

    public EmployeeDirectoryClient(
            RestClient.Builder builder,
            @Value("${app.services.employees-url}") String employeesUrl,
            @Value("${app.internal.token}") String internalServiceToken) {
        this.restClient = builder
                .baseUrl(employeesUrl)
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

    public EmployeeInfo findById(Long employeeId) {
        try {
            EmployeeInfo employee = restClient.get()
                    .uri("/api/internal/employees/{id}", employeeId)
                    .retrieve()
                    .body(EmployeeInfo.class);
            if (employee == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY, "Respuesta vacía de employees-service");
            }
            return employee;
        } catch (HttpClientErrorException.NotFound exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Empleado no encontrado");
        } catch (HttpClientErrorException.Forbidden exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY, "employees-service rechazó el token interno");
        } catch (RestClientException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY, "No se pudo consultar employees-service");
        }
    }
}
