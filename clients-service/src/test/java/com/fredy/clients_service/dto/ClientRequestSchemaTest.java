package com.fredy.clients_service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientRequestSchemaTest {

    // Regresión: el ejemplo de Swagger era "STANDARD", que no existe en ClientType
    // y hacía que "Try it out" respondiera 400.
    @Test
    void enumExamplesInSwaggerAreValidValues() {
        for (RecordComponent component : ClientRequest.class.getRecordComponents()) {
            if (!component.getType().isEnum()) {
                continue;
            }
            Schema schema = component.getAccessor().getAnnotation(Schema.class);
            assertNotNull(schema, component.getName() + " debe documentar un ejemplo");
            boolean valid = Arrays.stream(component.getType().getEnumConstants())
                    .anyMatch(value -> ((Enum<?>) value).name().equals(schema.example()));
            assertTrue(valid, component.getName() + " tiene un ejemplo inválido: " + schema.example());
        }
    }
}
