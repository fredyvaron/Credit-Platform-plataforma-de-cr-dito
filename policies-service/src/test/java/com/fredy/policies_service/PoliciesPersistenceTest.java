package com.fredy.policies_service;

import com.fredy.policies_service.entity.PolicyApprovalRule;
import com.fredy.policies_service.entity.RiskLevel;
import com.fredy.policies_service.entity.RiskPolicy;
import com.fredy.policies_service.repository.RiskPolicyRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PoliciesPersistenceTest {

    private static final String DB_URL = System.getProperty(
            "test.db.url", "jdbc:postgresql://localhost:5432/credit_policies_test");
    private static final String DB_USER = System.getProperty("test.db.user", "policies_user");
    private static final String DB_PASSWORD = System.getProperty("test.db.password", "policies_pass");

    @Test
    void liquibaseCreatesSchemaAndDataSurvivesRestart() {
        String policyName = "POL-" + UUID.randomUUID();

        try (ConfigurableApplicationContext first = start(true)) {
            RiskPolicyRepository repository = first.getBean(RiskPolicyRepository.class);
            RiskPolicy policy = new RiskPolicy();
            policy.setPolicyName(policyName);
            policy.setMinScore(60);
            policy.setMaxAmountAutoApprove(new BigDecimal("5000.00"));
            policy.setActive(true);
            PolicyApprovalRule rule = new PolicyApprovalRule();
            rule.setMinAmount(new BigDecimal("0.00"));
            rule.setMaxAmount(new BigDecimal("5000.00"));
            rule.setOfficeRiskLevel(RiskLevel.MEDIUM);
            rule.setRequiredRole("GERENTE_SUCURSAL");
            rule.setOfficeScoped(true);
            rule.setPriority(10);
            rule.setActive(true);
            policy.addApprovalRule(rule);
            repository.saveAndFlush(policy);

            assertTrue(repository.findAll().stream()
                    .anyMatch(saved -> policyName.equals(saved.getPolicyName())));

            RiskPolicy secondActive = new RiskPolicy();
            secondActive.setPolicyName("POL-SECOND-ACTIVE");
            secondActive.setMinScore(60);
            secondActive.setMaxAmountAutoApprove(new BigDecimal("5000.00"));
            secondActive.setActive(true);
            assertThrows(
                    DataIntegrityViolationException.class,
                    () -> repository.saveAndFlush(secondActive));

            RiskPolicy invalid = new RiskPolicy();
            invalid.setPolicyName("POL-INVALID");
            invalid.setMinScore(101);
            invalid.setMaxAmountAutoApprove(new BigDecimal("5000.00"));
            assertThrows(DataIntegrityViolationException.class, () -> repository.saveAndFlush(invalid));
        }

        try (ConfigurableApplicationContext second = start(false)) {
            RiskPolicyRepository repository = second.getBean(RiskPolicyRepository.class);
            assertEquals(1, repository.count());
            assertEquals(policyName, repository.findAll().getFirst().getPolicyName());
            assertEquals(1, repository.findAll().getFirst().getApprovalRules().size());
            assertEquals(RiskLevel.MEDIUM, repository.findAll().getFirst().getApprovalRules().getFirst().getOfficeRiskLevel());
        }
    }

    private ConfigurableApplicationContext start(boolean dropFirst) {
        if (!DB_URL.contains("_test")) {
            throw new IllegalStateException("Refusing to run persistence test against a non-test database");
        }
        return new SpringApplicationBuilder(PoliciesApplication.class)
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
