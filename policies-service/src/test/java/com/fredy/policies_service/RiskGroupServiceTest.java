package com.fredy.policies_service;

import com.fredy.policies_service.dto.RiskGroupRequest;
import com.fredy.policies_service.dto.RiskGroupsUpdateRequest;
import com.fredy.policies_service.entity.ReferenceAuditEvent;
import com.fredy.policies_service.entity.RiskGroup;
import com.fredy.policies_service.repository.ReferenceAuditRepository;
import com.fredy.policies_service.repository.RiskGroupRepository;
import com.fredy.policies_service.service.RiskGroupService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RiskGroupServiceTest {
    private final RiskGroupRepository repository = mock(RiskGroupRepository.class);
    private final ReferenceAuditRepository audits = mock(ReferenceAuditRepository.class);
    private final RiskGroupService service = new RiskGroupService(
            repository, audits, Clock.fixed(Instant.parse("2026-12-05T15:00:00Z"), ZoneOffset.UTC));

    /** Mismos rangos que carga la migración 008. */
    static List<RiskGroupRequest> seededGroups() {
        return List.of(
                group("GR0", 0, 0),
                group("GR1", 851, 999, "LOW", "STANDARD_FLOW"),
                group("GR2", 721, 850, "LOW", "STANDARD_FLOW"),
                group("GR3", 601, 720, "MEDIUM", "STANDARD_FLOW"),
                group("GR4", 501, 600),
                group("GR5", 401, 500),
                group("GR6", 301, 400),
                group("GR7", 1, 300));
    }

    @Test
    void seededGroupsCoverWholeScoreRange() {
        when(repository.findAllByOrderByCodeAsc()).thenReturn(List.of());
        when(repository.saveAllAndFlush(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        service.replaceAll(new RiskGroupsUpdateRequest(seededGroups(), "Carga"), "gerente", "GERENTE_RIESGO");

        verify(repository).saveAllAndFlush(anyList());
    }

    @Test
    void rejectsGapsOverlapsDuplicatesAndIncompleteRange() {
        List<List<RiskGroupRequest>> invalid = List.of(
                List.of(group("GR0", 0, 0), group("GR1", 2, 999)),
                List.of(group("GR0", 0, 10), group("GR1", 10, 999)),
                List.of(group("GR0", 0, 0), group("GR0", 1, 999)),
                List.of(group("GR0", 0, 0), group("GR1", 1, 998)),
                List.of(group("GR1", 1, 999)),
                List.of(group("GR0", 0, 500), group("GR1", 900, 400)));

        for (List<RiskGroupRequest> groups : invalid) {
            assertThrows(IllegalArgumentException.class, () -> service.replaceAll(
                    new RiskGroupsUpdateRequest(groups, "Ajuste"), "gerente", "GERENTE_RIESGO"));
        }
        verify(repository, never()).saveAllAndFlush(anyList());
        verify(audits, never()).save(any());
    }

    @Test
    void onlyRiskManagerCanReplaceGroups() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.replaceAll(
                        new RiskGroupsUpdateRequest(seededGroups(), "Ajuste"), "analista", "ANALISTA_RIESGOS"));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(repository, never()).saveAllAndFlush(anyList());
    }

    @Test
    void updatesExistingGroupsInactivatesMissingOnesAndAudits() {
        List<RiskGroup> existing = new ArrayList<>();
        existing.add(entity("GR0", 0, 0));
        existing.add(entity("GR1", 1, 500));
        existing.add(entity("GR9", 501, 999));
        when(repository.findAllByOrderByCodeAsc()).thenReturn(existing);
        when(repository.saveAllAndFlush(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        service.replaceAll(new RiskGroupsUpdateRequest(
                List.of(group("GR0", 0, 0), group("GR1", 1, 999)), "  Nuevo corte  "),
                "gerente", "GERENTE_RIESGO");

        assertEquals(999, existing.get(1).getMaxScore());
        assertEquals("gerente", existing.get(1).getUpdatedBy());
        assertEquals("INACTIVE", existing.get(2).getStatus());
        ArgumentCaptor<ReferenceAuditEvent> audit = ArgumentCaptor.forClass(ReferenceAuditEvent.class);
        verify(audits).save(audit.capture());
        assertEquals("Nuevo corte", audit.getValue().getReason());
        assertEquals("GR0:0-0:HIGH:MANUAL_REVIEW:ACTIVE;GR1:1-500:HIGH:MANUAL_REVIEW:ACTIVE;"
                + "GR9:501-999:HIGH:MANUAL_REVIEW:ACTIVE", audit.getValue().getPreviousValue());
        assertTrue(audit.getValue().getNewValue().contains("GR9:501-999:HIGH:MANUAL_REVIEW:INACTIVE"));
    }

    private static RiskGroupRequest group(String code, int min, int max) {
        return group(code, min, max, "HIGH", "MANUAL_REVIEW");
    }

    private static RiskGroupRequest group(String code, int min, int max, String level, String decision) {
        return new RiskGroupRequest(code, "Grupo " + code, min, max, level, decision);
    }

    @Test
    void storesRiskLevelAndDecisionOfEachGroup() {
        when(repository.findAllByOrderByCodeAsc()).thenReturn(List.of());
        when(repository.saveAllAndFlush(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        service.replaceAll(new RiskGroupsUpdateRequest(seededGroups(), "Carga"), "gerente", "GERENTE_RIESGO");
        @SuppressWarnings("unchecked")
        org.mockito.ArgumentCaptor<List<RiskGroup>> captor = org.mockito.ArgumentCaptor.forClass(List.class);
        verify(repository).saveAllAndFlush(captor.capture());
        List<RiskGroup> saved = captor.getValue();

        RiskGroup gr1 = saved.stream().filter(group -> group.getCode().equals("GR1")).findFirst().orElseThrow();
        assertEquals("LOW", gr1.getRiskLevel());
        assertEquals("STANDARD_FLOW", gr1.getDecision());
        RiskGroup gr7 = saved.stream().filter(group -> group.getCode().equals("GR7")).findFirst().orElseThrow();
        assertEquals("HIGH", gr7.getRiskLevel());
        assertEquals("MANUAL_REVIEW", gr7.getDecision());
    }

    private static RiskGroup entity(String code, int min, int max) {
        RiskGroup group = new RiskGroup();
        group.setCode(code);
        group.setName("Grupo " + code);
        group.setMinScore(min);
        group.setMaxScore(max);
        group.setStatus("ACTIVE");
        group.setCreatedBy("SYSTEM");
        group.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        return group;
    }
}
