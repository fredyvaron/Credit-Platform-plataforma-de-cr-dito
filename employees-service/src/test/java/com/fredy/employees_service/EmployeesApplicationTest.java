package com.fredy.employees_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmployeesApplicationTest {

    @Test
    void applicationClassHasMainMethodAndAnnotation() throws NoSuchMethodException {
        assertNotNull(EmployeesApplication.class.getDeclaredMethod("main", String[].class));
        assertTrue(EmployeesApplication.class.isAnnotationPresent(SpringBootApplication.class));
    }
}
