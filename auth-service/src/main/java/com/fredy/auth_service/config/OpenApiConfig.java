package com.fredy.auth_service.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI openAPI() {
        final String scheme = "bearerAuth";
        return new OpenAPI()
                .info(new Info()
                        .title("Auth Service - Credit Platform")
                        .version("v1")
                        .description("Autenticación, emisión de JWT y administración de usuarios."))
                .addSecurityItem(new SecurityRequirement().addList(scheme))
                .components(new Components().addSecuritySchemes(scheme,
                        new SecurityScheme()
                                .name(scheme)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }

    // Solo para demo local: la clave llega por variable de entorno y nunca se escribe en el repositorio.
    @Bean
    OpenApiCustomizer loginPasswordExample(@Value("${SMOKE_DEMO_PASSWORD:}") String demoPassword) {
        return openApi -> {
            if (!demoPassword.isBlank()) {
                Schema<?> login = openApi.getComponents().getSchemas().get("LoginRequest");
                login.getProperties().get("password").setExample(demoPassword);
            }
        };
    }
}
