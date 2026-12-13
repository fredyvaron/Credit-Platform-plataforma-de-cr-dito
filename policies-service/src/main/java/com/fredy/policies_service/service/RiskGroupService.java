package com.fredy.policies_service.service;

import com.fredy.policies_service.dto.RiskGroupRequest;
import com.fredy.policies_service.dto.RiskGroupsUpdateRequest;
import com.fredy.policies_service.entity.ReferenceAuditEvent;
import com.fredy.policies_service.entity.RiskGroup;
import com.fredy.policies_service.repository.ReferenceAuditRepository;
import com.fredy.policies_service.repository.RiskGroupRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class RiskGroupService {
    public static final String AUDIT_TYPE = "RISK_GROUPS";
    public static final String AUDIT_KEY = "ALL";
    static final int MIN_SCORE = 0;
    static final int MAX_SCORE = 999;

    private final RiskGroupRepository repository;
    private final ReferenceAuditRepository auditRepository;
    private final Clock clock;

    public RiskGroupService(
            RiskGroupRepository repository,
            ReferenceAuditRepository auditRepository,
            Clock clock) {
        this.repository = repository;
        this.auditRepository = auditRepository;
        this.clock = clock;
    }

    public List<RiskGroup> findAll() {
        return repository.findAllByOrderByCodeAsc();
    }

    public List<ReferenceAuditEvent> audit() {
        return auditRepository.findByEntityTypeAndEntityKeyOrderByCreatedAtDescIdDesc(AUDIT_TYPE, AUDIT_KEY);
    }

    /**
     * Reemplaza la tabla completa: los grupos enviados quedan activos y deben cubrir
     * el rango 0-999 sin huecos ni solapes; los que no se envían quedan inactivos.
     */
    @Transactional
    public List<RiskGroup> replaceAll(RiskGroupsUpdateRequest request, String actor, String role) {
        RiskManagerAccess.require(role);
        validateCoverage(request.groups());

        List<RiskGroup> existing = new ArrayList<>(repository.findAllByOrderByCodeAsc());
        String previous = describe(existing);
        Map<String, RiskGroup> byCode = existing.stream()
                .collect(Collectors.toMap(RiskGroup::getCode, Function.identity()));
        Instant now = Instant.now(clock);
        Set<String> requested = new HashSet<>();

        for (RiskGroupRequest item : request.groups()) {
            requested.add(item.code());
            RiskGroup group = byCode.get(item.code());
            if (group == null) {
                group = new RiskGroup();
                group.setCode(item.code());
                group.setCreatedBy(actor);
                group.setCreatedAt(now);
                existing.add(group);
            } else {
                group.setUpdatedBy(actor);
                group.setUpdatedAt(now);
            }
            group.setName(item.name().trim());
            group.setMinScore(item.minScore());
            group.setMaxScore(item.maxScore());
            group.setRiskLevel(item.riskLevel());
            group.setDecision(item.decision());
            group.setStatus("ACTIVE");
        }
        for (RiskGroup group : existing) {
            if (!requested.contains(group.getCode()) && "ACTIVE".equals(group.getStatus())) {
                group.setStatus("INACTIVE");
                group.setUpdatedBy(actor);
                group.setUpdatedAt(now);
            }
        }

        List<RiskGroup> saved = repository.saveAllAndFlush(existing);
        auditRepository.save(new ReferenceAuditEvent(
                AUDIT_TYPE,
                AUDIT_KEY,
                "UPDATED",
                actor,
                request.changeReason().trim(),
                previous,
                describe(saved),
                now));
        return repository.findAllByOrderByCodeAsc();
    }

    static void validateCoverage(List<RiskGroupRequest> groups) {
        Set<String> codes = new HashSet<>();
        for (RiskGroupRequest group : groups) {
            if (!codes.add(group.code())) {
                throw new IllegalArgumentException("Código de grupo repetido: " + group.code());
            }
            if (group.minScore() > group.maxScore()) {
                throw new IllegalArgumentException(
                        group.code() + ": el puntaje mínimo no puede superar el máximo");
            }
        }
        List<RiskGroupRequest> sorted = groups.stream()
                .sorted(Comparator.comparingInt(RiskGroupRequest::minScore))
                .toList();
        int expectedMin = MIN_SCORE;
        for (RiskGroupRequest group : sorted) {
            if (group.minScore() != expectedMin) {
                throw new IllegalArgumentException(group.minScore() > expectedMin
                        ? "Hay un hueco de puntaje antes de " + group.code() + " (falta desde " + expectedMin + ")"
                        : group.code() + " se solapa con otro grupo desde " + group.minScore());
            }
            expectedMin = group.maxScore() + 1;
        }
        if (expectedMin != MAX_SCORE + 1) {
            throw new IllegalArgumentException(
                    "Los grupos deben cubrir hasta " + MAX_SCORE + " (falta desde " + expectedMin + ")");
        }
    }

    private static String describe(List<RiskGroup> groups) {
        return groups.stream()
                .sorted(Comparator.comparing(RiskGroup::getCode))
                .map(group -> group.getCode() + ":" + group.getMinScore() + "-" + group.getMaxScore()
                        + ":" + group.getRiskLevel() + ":" + group.getDecision() + ":" + group.getStatus())
                .collect(Collectors.joining(";"));
    }
}
