package com.fredy.policies_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PoliciesApplicationTest {

    @Test
    void applicationClassHasMainMethodAndAnnotation() throws NoSuchMethodException {
        assertNotNull(PoliciesApplication.class.getDeclaredMethod("main", String[].class));
        assertTrue(PoliciesApplication.class.isAnnotationPresent(SpringBootApplication.class));
    }
}
