package com.fredy.risks_service.service.policy;

import com.fredy.risks_service.client.PolicyRulesSnapshot;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

/**
 * Variables de origen PROVIDER del catálogo de políticas: las calcula este servicio, no las envía
 * el cliente. Una variable PROVIDER nueva requiere código aquí y su alta por migración en policies.
 */
@Component
public class ProviderVariables {
    public static final String APPLICANT_AGE = "APPLICANT_AGE";
    public static final String RISK_GROUP = "RISK_GROUP";
    public static final String BUREAU_SCORE = "BUREAU_SCORE";
    private static final ZoneId COLOMBIA = ZoneId.of("America/Bogota");

    private final Clock clock;

    public ProviderVariables(Clock clock) {
        this.clock = clock;
    }

    /** Edad en años cumplidos (hora de Colombia); null para personas jurídicas o sin fecha. */
    public Integer applicantAge(String clientType, LocalDate birthDate) {
        if ("PERSONA_JURIDICA".equals(clientType) || birthDate == null) {
            return null;
        }
        return Period.between(birthDate, LocalDate.now(clock.withZone(COLOMBIA))).getYears();
    }

    /** Grupo cuyo rango de score de buró contiene el score; null si ninguno. */
    public static PolicyRulesSnapshot.RiskGroupBand riskGroupFor(
            Integer score, List<PolicyRulesSnapshot.RiskGroupBand> groups) {
        if (score == null || groups == null) {
            return null;
        }
        return groups.stream()
                .filter(group -> score >= group.minScore() && score <= group.maxScore())
                .findFirst()
                .orElse(null);
    }

    public void put(Map<String, String> facts, Integer age, String riskGroup, Integer bureauScore) {
        facts.put(APPLICANT_AGE, age == null ? null : age.toString());
        facts.put(RISK_GROUP, riskGroup);
        facts.put(BUREAU_SCORE, bureauScore == null ? null : bureauScore.toString());
    }
}
