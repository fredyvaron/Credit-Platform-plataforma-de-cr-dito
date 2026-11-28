package com.fredy.offices_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OfficesApplicationTest {

    @Test
    void applicationClassHasMainMethodAndAnnotation() throws NoSuchMethodException {
        assertNotNull(OfficesApplication.class.getDeclaredMethod("main", String[].class));
        assertTrue(OfficesApplication.class.isAnnotationPresent(SpringBootApplication.class));
    }
}
