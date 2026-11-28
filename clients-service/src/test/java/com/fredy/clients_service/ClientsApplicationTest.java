package com.fredy.clients_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientsApplicationTest {

    @Test
    void applicationClassHasMainMethodAndAnnotation() throws NoSuchMethodException {
        assertNotNull(ClientsApplication.class.getDeclaredMethod("main", String[].class));
        assertTrue(ClientsApplication.class.isAnnotationPresent(SpringBootApplication.class));
    }
}
