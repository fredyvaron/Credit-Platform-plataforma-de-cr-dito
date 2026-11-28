package com.fredy.auth_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url=jdbc:postgresql://localhost:5432/credit_auth_test",
                "spring.datasource.username=auth_user",
                "spring.datasource.password=auth_pass",
                "spring.liquibase.drop-first=true",
                "app.jwt.secret=test-secret-with-at-least-thirty-two-bytes",
                "app.jwt.issuer=auth-service",
                "app.jwt.ttl=PT10M"
        })
class AuthApplicationTest {

    @Test
    void applicationClassHasMainMethodAndAnnotation() throws NoSuchMethodException {
        assertNotNull(AuthApplication.class.getDeclaredMethod("main", String[].class));
        assertTrue(AuthApplication.class.isAnnotationPresent(SpringBootApplication.class));
    }

    @Test
    void contextLoads() {
    }
}
