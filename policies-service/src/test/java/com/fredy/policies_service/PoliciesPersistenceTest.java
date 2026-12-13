package com.fredy.policies_service;

import com.fredy.policies_service.dto.RiskGroupRequest;
import com.fredy.policies_service.entity.MinimumWage;
import com.fredy.policies_service.entity.PolicyApprovalRule;
import com.fredy.policies_service.entity.RiskGroup;
import com.fredy.policies_service.repository.MinimumWageRepository;
import com.fredy.policies_service.repository.RiskGroupRepository;
import com.fredy.policies_service.entity.RiskLevel;
import com.fredy.policies_service.entity.RiskPolicy;
import com.fredy.policies_service.repository.RiskPolicyRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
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
            first.getBean(com.fredy.policies_service.service.PolicyRuleFactory.class)
                    .build(PolicyRulesTest.initialRules())
                    .forEach(policy::addRule);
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
            // Las reglas son colecciones lazy: se leen dentro de una transacción, como en el servicio.
            new org.springframework.transaction.support.TransactionTemplate(
                    second.getBean(org.springframework.transaction.PlatformTransactionManager.class))
                    .executeWithoutResult(status -> {
                        RiskPolicy reloaded = repository.findFirstByActiveTrueOrderByIdDesc().orElseThrow();
                        assertEquals(java.util.List.of("AGE_MIN_18", "GR_LOW_INCOME"), reloaded.getRules().stream()
                                .map(com.fredy.policies_service.entity.PolicyRule::getCode).toList());
                        assertEquals(java.util.List.of("RISK_GROUP", "MONTHLY_INCOME"),
                                reloaded.getRules().stream().skip(1).findFirst().orElseThrow().getConditions().stream()
                                        .map(com.fredy.policies_service.entity.PolicyRuleCondition::getVariableCode)
                                        .toList());
                        assertEquals("ANALYSIS", reloaded.getRules().iterator().next().getStage());
                    });
            assertEquals(11, second.getBean(com.fredy.policies_service.repository.PolicyVariableRepository.class).count());
        }
    }

    @Test
    void referenceDataMigrationSeedsSalariesAndCompleteRiskGroups() {
        try (ConfigurableApplicationContext context = start(true)) {
            MinimumWageRepository wages = context.getBean(MinimumWageRepository.class);
            MinimumWage wage2026 = wages.findByValidYear(2026).orElseThrow();
            assertEquals(0, new BigDecimal("1750905.00").compareTo(wage2026.getBaseSalary()));
            assertEquals(0, new BigDecimal("2000000.00").compareTo(wage2026.getSalaryWithTransport()));
            assertEquals("ACTIVE", wage2026.getStatus());
            assertEquals("SYSTEM", wage2026.getCreatedBy());

            MinimumWage invalid = new MinimumWage();
            invalid.setValidYear(2030);
            invalid.setStatus("ACTIVE");
            invalid.setBaseSalary(new BigDecimal("2000000.00"));
            invalid.setSalaryWithTransport(new BigDecimal("1000000.00"));
            invalid.setCreatedBy("test");
            invalid.setCreatedAt(Instant.now());
            assertThrows(DataIntegrityViolationException.class, () -> wages.saveAndFlush(invalid));

            List<RiskGroup> groups = context.getBean(RiskGroupRepository.class).findAllByOrderByCodeAsc();
            assertEquals(8, groups.size());
            for (RiskGroupRequest seeded : RiskGroupServiceTest.seededGroups()) {
                RiskGroup saved = groups.stream()
                        .filter(group -> group.getCode().equals(seeded.code())).findFirst().orElseThrow();
                assertEquals(seeded.minScore(), saved.getMinScore());
                assertEquals(seeded.maxScore(), saved.getMaxScore());
                assertEquals(seeded.riskLevel(), saved.getRiskLevel());
                assertEquals(seeded.decision(), saved.getDecision());
                assertEquals("ACTIVE", saved.getStatus());
            }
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
