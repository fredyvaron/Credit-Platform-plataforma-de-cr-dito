package com.fredy.credits_service.controller;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ApiExceptionHandlerTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    /** Regresión defecto 2: la violación del índice único debe responder 409, nunca 500. */
    @Test
    void dataIntegrityViolationMapsToConflict() {
        ResponseEntity<Map<String, String>> response = handler.dataConflict();

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("El registro ya existe o viola una restricción", response.getBody().get("error"));
    }
}
