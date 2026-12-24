package com.fredy.auth_service.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OpenApiConfigTest {

    private static final String DEFAULT_EXAMPLE = "ejemplo-por-defecto";

    @Test
    void usesConfiguredPasswordAsLoginExample() {
        assertEquals("clave-de-prueba", passwordExampleWith("clave-de-prueba"));
    }

    @Test
    void keepsDefaultExampleWhenPasswordIsNotConfigured() {
        assertEquals(DEFAULT_EXAMPLE, passwordExampleWith(""));
    }

    private Object passwordExampleWith(String demoPassword) {
        Schema<?> password = new StringSchema().example(DEFAULT_EXAMPLE);
        OpenAPI openApi = new OpenAPI().components(new Components()
                .addSchemas("LoginRequest", new ObjectSchema().addProperty("password", password)));

        new OpenApiConfig().loginPasswordExample(demoPassword).customise(openApi);

        return password.getExample();
    }
}
