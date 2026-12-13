package com.fredy.employees_service.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Regresión: un error inesperado no debe filtrar detalles internos ni cambiar los 4xx de Spring. */
class UnexpectedErrorHandlerTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void unexpectedErrorReturnsFixedMessageWithTrackingCode() throws Exception {
        MDC.put("correlationId", "corr-123");

        ResponseEntity<Map<String, String>> response =
                handler.unexpected(new NullPointerException("detalle interno jdbc:postgresql://db"));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertEquals("Error interno. Código de seguimiento: corr-123", response.getBody().get("error"));
        assertEquals("corr-123", response.getBody().get("correlationId"));
        assertFalse(response.getBody().toString().contains("jdbc"));
    }

    @Test
    void springErrorsKeepTheirStatus() throws Exception {
        ResponseEntity<Map<String, String>> response =
                handler.unexpected(new ResponseStatusException(HttpStatus.NOT_FOUND));

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals("Recurso no encontrado", response.getBody().get("error"));
    }

    @Test
    void malformedBodyStaysBadRequest() throws Exception {
        ResponseEntity<Map<String, String>> response = handler.unexpected(
                new HttpMessageNotReadableException("JSON parse error", new MockHttpInputMessage(new byte[0])));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("Solicitud inválida", response.getBody().get("error"));
    }

    @Test
    void securityErrorsAreLeftToSpringSecurity() {
        assertThrows(AccessDeniedException.class,
                () -> handler.unexpected(new AccessDeniedException("denegado")));
    }
}
