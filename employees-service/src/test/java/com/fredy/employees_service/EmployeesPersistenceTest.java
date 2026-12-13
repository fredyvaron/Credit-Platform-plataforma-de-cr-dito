package com.fredy.employees_service;

import com.fredy.employees_service.entity.Employee;
import com.fredy.employees_service.entity.EmployeeRole;
import com.fredy.employees_service.repository.EmployeeRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmployeesPersistenceTest {

    private static final String DB_URL = System.getProperty(
            "test.db.url", "jdbc:postgresql://localhost:5432/credit_employees_test");
    private static final String DB_USER = System.getProperty("test.db.user", "employees_user");
    private static final String DB_PASSWORD = System.getProperty("test.db.password", "employees_pass");

    @Test
    void liquibaseCreatesSchemaAndDataSurvivesRestart() {
        String document = "DOC-" + UUID.randomUUID();

        try (ConfigurableApplicationContext first = start(true)) {
            EmployeeRepository repository = first.getBean(EmployeeRepository.class);
            Employee employee = new Employee();
            employee.setDocumentNumber(document);
            employee.setFullName("Empleado Fase 2");
            employee.setRole(EmployeeRole.ANALISTA_CREDITO);
            assertTrue(employee.isActive());
            repository.saveAndFlush(employee);
            employee.setActive(false);
            employee.setDeactivatedBy("hr.admin");
            employee.setDeactivatedAt(java.time.Instant.now());
            repository.saveAndFlush(employee);

            assertTrue(repository.findAll().stream()
                    .anyMatch(saved -> document.equals(saved.getDocumentNumber())));

            Employee duplicate = new Employee();
            duplicate.setDocumentNumber(document);
            duplicate.setFullName("Duplicado");
            assertThrows(DataIntegrityViolationException.class, () -> repository.saveAndFlush(duplicate));
        }

        try (ConfigurableApplicationContext second = start(false)) {
            EmployeeRepository repository = second.getBean(EmployeeRepository.class);
            assertEquals(1, repository.count());
            assertEquals(document, repository.findAll().getFirst().getDocumentNumber());
            assertEquals(false, repository.findAll().getFirst().isActive());
            assertEquals("hr.admin", repository.findAll().getFirst().getDeactivatedBy());
        }
    }

    private ConfigurableApplicationContext start(boolean dropFirst) {
        if (!DB_URL.contains("_test")) {
            throw new IllegalStateException("Refusing to run persistence test against a non-test database");
        }
        return new SpringApplicationBuilder(EmployeesApplication.class)
                .run(
                        "--server.port=0",
                        "--spring.datasource.url=" + DB_URL,
                        "--spring.datasource.username=" + DB_USER,
                        "--spring.datasource.password=" + DB_PASSWORD,
                        "--spring.liquibase.drop-first=" + dropFirst,
                        "--spring.jpa.hibernate.ddl-auto=validate",
                        "--spring.jpa.show-sql=false",
                        "--app.jwt.secret=test-secret-with-at-least-thirty-two-bytes",
                        "--app.jwt.issuer=auth-service",
                        "--app.internal.token=test-internal-token");
    }
}
