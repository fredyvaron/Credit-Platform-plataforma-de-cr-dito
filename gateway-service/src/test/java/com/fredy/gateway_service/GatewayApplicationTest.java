package com.fredy.gateway_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "app.jwt.secret=test-secret-with-at-least-thirty-two-bytes",
                "app.jwt.issuer=auth-service"
        })
class GatewayApplicationTest {

    @Test
    void applicationClassHasMainMethodAndAnnotation() throws NoSuchMethodException {
        assertNotNull(GatewayApplication.class.getDeclaredMethod("main", String[].class));
        assertTrue(GatewayApplication.class.isAnnotationPresent(SpringBootApplication.class));
    }

    @Test
    void contextLoads() {
    }
}
