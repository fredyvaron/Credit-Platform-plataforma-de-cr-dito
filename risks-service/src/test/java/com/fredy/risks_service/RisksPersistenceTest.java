package com.fredy.risks_service;

import com.fredy.risks_service.entity.RiskEvaluation;
import com.fredy.risks_service.repository.RiskEvaluationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RisksPersistenceTest {

    private static final String DB_URL = System.getProperty(
            "test.db.url", "jdbc:postgresql://localhost:5432/credit_risks_test");
    private static final String DB_USER = System.getProperty("test.db.user", "risks_user");
    private static final String DB_PASSWORD = System.getProperty("test.db.password", "risks_pass");

    @Test
    void liquibaseCreatesSchemaAndDataSurvivesRestart() {
        String analyst = "AN-" + UUID.randomUUID();

        try (ConfigurableApplicationContext first = start(true)) {
            RiskEvaluationRepository repository = first.getBean(RiskEvaluationRepository.class);
            RiskEvaluation evaluation = new RiskEvaluation();
            evaluation.setCreditRequestId(1L);
            evaluation.setScore(75);
            evaluation.setResult("APTO");
            evaluation.setAnalystName(analyst);
            evaluation.setInputHash("a".repeat(64));
            repository.saveAndFlush(evaluation);
            com.fredy.risks_service.entity.RiskEvaluationRuleResult detail =
                    new com.fredy.risks_service.entity.RiskEvaluationRuleResult();
            detail.setEvaluationId(evaluation.getId());
            detail.setPosition(0);
            detail.setRuleCode("GR_LOW_INCOME");
            detail.setRuleName("Grupo con ingreso bajo");
            detail.setRuleMessage("Ingreso bajo");
            detail.setVariableCode("MONTHLY_INCOME");
            detail.setVariableLabel("Ingreso mensual");
            detail.setOperator("LT");
            detail.setThreshold("1750905.00");
            detail.setActualValue("1000000");
            detail.setReferenceCode("MINIMUM_WAGE_BASE");
            detail.setReferenceYear(2026);
            detail.setMultiplier(java.math.BigDecimal.ONE);
            first.getBean(com.fredy.risks_service.repository.RiskEvaluationRuleResultRepository.class)
                    .saveAndFlush(detail);

            assertTrue(repository.findAll().stream()
                    .anyMatch(saved -> analyst.equals(saved.getAnalystName())));

            RiskEvaluation invalid = new RiskEvaluation();
            invalid.setCreditRequestId(2L);
            invalid.setScore(101);
            invalid.setResult("INVALIDO");
            assertThrows(DataIntegrityViolationException.class, () -> repository.saveAndFlush(invalid));
        }

        try (ConfigurableApplicationContext second = start(false)) {
            RiskEvaluationRepository repository = second.getBean(RiskEvaluationRepository.class);
            assertEquals(1, repository.count());
            assertEquals(analyst, repository.findAll().getFirst().getAnalystName());
            assertEquals("a".repeat(64), repository.findAll().getFirst().getInputHash());
            assertEquals("1750905.00", second.getBean(
                    com.fredy.risks_service.repository.RiskEvaluationRuleResultRepository.class)
                    .findAllByEvaluationIdOrderByPositionAsc(repository.findAll().getFirst().getId())
                    .getFirst().getThreshold());
        }
    }

    private ConfigurableApplicationContext start(boolean dropFirst) {
        if (!DB_URL.contains("_test")) {
            throw new IllegalStateException("Refusing to run persistence test against a non-test database");
        }
        return new SpringApplicationBuilder(RisksApplication.class)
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
                        "--app.internal.token=test-internal-token-with-at-least-thirty-two-bytes");
    }
}
