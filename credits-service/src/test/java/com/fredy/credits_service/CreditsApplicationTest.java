package com.fredy.credits_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CreditsApplicationTest {

    @Test
    void applicationClassHasMainMethodAndAnnotation() throws NoSuchMethodException {
        assertNotNull(CreditsApplication.class.getDeclaredMethod("main", String[].class));
        assertTrue(CreditsApplication.class.isAnnotationPresent(SpringBootApplication.class));
    }
}
