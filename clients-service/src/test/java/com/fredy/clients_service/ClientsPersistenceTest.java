package com.fredy.clients_service;

import com.fredy.clients_service.entity.Client;
import com.fredy.clients_service.entity.ClientSegment;
import com.fredy.clients_service.entity.ClientSegmentAudit;
import com.fredy.clients_service.repository.ClientRepository;
import com.fredy.clients_service.repository.ClientSegmentAuditRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.UUID;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientsPersistenceTest {

    private static final String DB_URL = System.getProperty(
            "test.db.url", "jdbc:postgresql://localhost:5432/credit_clients_test");
    private static final String DB_USER = System.getProperty("test.db.user", "clients_user");
    private static final String DB_PASSWORD = System.getProperty("test.db.password", "clients_pass");

    @Test
    void liquibaseCreatesSchemaAndDataSurvivesRestart() {
        String document = "DOC-" + UUID.randomUUID();

        try (ConfigurableApplicationContext first = start(true)) {
            ClientRepository repository = first.getBean(ClientRepository.class);
            ClientSegmentAuditRepository audits = first.getBean(ClientSegmentAuditRepository.class);
            Client client = new Client();
            client.setDocumentNumber(document);
            client.setFullName("Cliente Fase 2");
            client.setBirthDate(java.time.LocalDate.of(1990, 5, 17));
            repository.saveAndFlush(client);

            assertTrue(repository.findAll().stream()
                    .anyMatch(saved -> document.equals(saved.getDocumentNumber())));
            assertEquals(ClientSegment.STANDARD.name(), client.getSegment());
            audits.saveAndFlush(new ClientSegmentAudit(
                    client.getId(),
                    "PYME",
                    ClientSegment.VIP,
                    "risk.manager",
                    "Clasificación validada",
                    Instant.now()));
            assertEquals(1, audits.findAllByClientIdOrderByChangedAtDesc(client.getId()).size());

            Client duplicate = new Client();
            duplicate.setDocumentNumber(document);
            duplicate.setFullName("Duplicado");
            assertThrows(DataIntegrityViolationException.class, () -> repository.saveAndFlush(duplicate));

            Client tooOld = new Client();
            tooOld.setDocumentNumber(document + "-OLD");
            tooOld.setFullName("Fecha inválida");
            tooOld.setBirthDate(java.time.LocalDate.of(1899, 12, 31));
            assertThrows(DataIntegrityViolationException.class, () -> repository.saveAndFlush(tooOld));
        }

        try (ConfigurableApplicationContext second = start(false)) {
            ClientRepository repository = second.getBean(ClientRepository.class);
            ClientSegmentAuditRepository audits = second.getBean(ClientSegmentAuditRepository.class);
            assertEquals(1, repository.count());
            assertEquals(document, repository.findAll().getFirst().getDocumentNumber());
            assertEquals(java.time.LocalDate.of(1990, 5, 17), repository.findAll().getFirst().getBirthDate());
            assertEquals(com.fredy.clients_service.entity.ClientType.PERSONA_NATURAL,
                    repository.findAll().getFirst().getClientType());
            assertEquals(1, audits.count());
        }
    }

    private ConfigurableApplicationContext start(boolean dropFirst) {
        if (!DB_URL.contains("_test")) {
            throw new IllegalStateException("Refusing to run persistence test against a non-test database");
        }
        return new SpringApplicationBuilder(ClientsApplication.class)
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
