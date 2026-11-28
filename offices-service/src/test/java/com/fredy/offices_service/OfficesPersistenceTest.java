package com.fredy.offices_service;

import com.fredy.offices_service.entity.Office;
import com.fredy.offices_service.entity.OfficeRiskLevel;
import com.fredy.offices_service.repository.OfficeRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OfficesPersistenceTest {

    private static final String DB_URL = System.getProperty(
            "test.db.url", "jdbc:postgresql://localhost:5432/credit_offices_test");
    private static final String DB_USER = System.getProperty("test.db.user", "offices_user");
    private static final String DB_PASSWORD = System.getProperty("test.db.password", "offices_pass");

    @Test
    void liquibaseCreatesSchemaAndDataSurvivesRestart() {
        String code = "OFF-" + UUID.randomUUID();

        try (ConfigurableApplicationContext first = start(true)) {
            OfficeRepository repository = first.getBean(OfficeRepository.class);
            repository.saveAndFlush(office(code));

            assertTrue(repository.findAll().stream().anyMatch(saved -> code.equals(saved.getCode())));

            Office duplicate = office(code);
            assertThrows(DataIntegrityViolationException.class, () -> repository.saveAndFlush(duplicate));
        }

        try (ConfigurableApplicationContext second = start(false)) {
            OfficeRepository repository = second.getBean(OfficeRepository.class);
            assertEquals(1, repository.count());
            assertEquals(code, repository.findAll().getFirst().getCode());
            assertEquals(OfficeRiskLevel.MEDIUM, repository.findAll().getFirst().getRiskLevel());
        }
    }

    private Office office(String code) {
        Office office = new Office();
        office.setCode(code);
        office.setName("Oficina prueba");
        office.setAddress("Calle 1");
        office.setPhone("6010000000");
        office.setMunicipality("Bogota");
        office.setDepartment("Cundinamarca");
        office.setDaneCode("11001");
        office.setManagerName("Gerente");
        office.setRiskLevel(OfficeRiskLevel.MEDIUM);
        return office;
    }

    private ConfigurableApplicationContext start(boolean dropFirst) {
        if (!DB_URL.contains("_test")) {
            throw new IllegalStateException("Refusing to run persistence test against a non-test database");
        }
        return new SpringApplicationBuilder(OfficesApplication.class)
                .run(
                        "--server.port=0",
                        "--spring.datasource.url=" + DB_URL,
                        "--spring.datasource.username=" + DB_USER,
                        "--spring.datasource.password=" + DB_PASSWORD,
                        "--spring.liquibase.drop-first=" + dropFirst,
                        "--spring.jpa.hibernate.ddl-auto=validate",
                        "--spring.jpa.show-sql=false",
                        "--app.jwt.secret=test-secret-with-at-least-thirty-two-bytes",
                        "--app.jwt.issuer=auth-service");
    }
}
