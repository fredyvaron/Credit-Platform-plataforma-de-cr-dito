package com.fredy.risks_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RisksApplicationTest {

    @Test
    void applicationClassHasMainMethodAndAnnotation() throws NoSuchMethodException {
        assertNotNull(RisksApplication.class.getDeclaredMethod("main", String[].class));
        assertTrue(RisksApplication.class.isAnnotationPresent(SpringBootApplication.class));
    }
}
