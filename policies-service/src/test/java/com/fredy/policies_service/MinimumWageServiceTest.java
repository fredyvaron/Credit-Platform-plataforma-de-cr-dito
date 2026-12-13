package com.fredy.policies_service;

import com.fredy.policies_service.dto.MinimumWageRequest;
import com.fredy.policies_service.entity.MinimumWage;
import com.fredy.policies_service.entity.ReferenceAuditEvent;
import com.fredy.policies_service.repository.MinimumWageRepository;
import com.fredy.policies_service.repository.ReferenceAuditRepository;
import com.fredy.policies_service.service.MinimumWageService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MinimumWageServiceTest {
    // 2026-01-01 03:00 UTC es todavía 2025-12-31 en Bogotá.
    private static final Clock NEW_YEAR_UTC =
            Clock.fixed(Instant.parse("2026-01-01T03:00:00Z"), ZoneOffset.UTC);

    private final MinimumWageRepository repository = mock(MinimumWageRepository.class);
    private final ReferenceAuditRepository audits = mock(ReferenceAuditRepository.class);
    private final MinimumWageService service = new MinimumWageService(repository, audits, NEW_YEAR_UTC);

    @Test
    void currentBaseSalaryUsesColombianCalendarYear() {
        when(repository.findByValidYear(2025)).thenReturn(Optional.of(wage(2025, "ACTIVE", "1423500.00", "1623500.00")));

        assertEquals(new BigDecimal("1423500.00"), service.currentBaseSalary());
        verify(repository, never()).findByValidYear(2026);
    }

    @Test
    void currentBaseSalaryFailsWhenYearIsMissingOrInactive() {
        when(repository.findByValidYear(2025)).thenReturn(Optional.of(wage(2025, "INACTIVE", "1423500.00", "1623500.00")));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class, service::currentBaseSalary);
        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    }

    @Test
    void riskManagerCreatesYearWithAuthorshipAndAudit() {
        when(repository.findByValidYear(2027)).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any(MinimumWage.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MinimumWage created = service.create(request(2027, "1900000.00", "2160000.00"), "gerente", "GERENTE_RIESGO");

        assertEquals("gerente", created.getCreatedBy());
        assertEquals(Instant.parse("2026-01-01T03:00:00Z"), created.getCreatedAt());
        assertEquals("ACTIVE", created.getStatus());
        ArgumentCaptor<ReferenceAuditEvent> audit = ArgumentCaptor.forClass(ReferenceAuditEvent.class);
        verify(audits).save(audit.capture());
        assertEquals("2027", audit.getValue().getEntityKey());
        assertEquals("CREATED", audit.getValue().getAction());
        assertEquals("Decreto 2027", audit.getValue().getReason());
        assertNull(audit.getValue().getPreviousValue());
    }

    @Test
    void adjustmentKeepsPreviousValueInAudit() {
        MinimumWage existing = wage(2026, "ACTIVE", "1750905.00", "2000000.00");
        when(repository.findByValidYear(2026)).thenReturn(Optional.of(existing));
        when(repository.saveAndFlush(existing)).thenReturn(existing);

        MinimumWage updated = service.update(
                2026, request(2026, "1750905.00", "2001000.00"), "gerente", "GERENTE_RIESGO");

        assertEquals(new BigDecimal("2001000.00"), updated.getSalaryWithTransport());
        assertEquals("gerente", updated.getUpdatedBy());
        ArgumentCaptor<ReferenceAuditEvent> audit = ArgumentCaptor.forClass(ReferenceAuditEvent.class);
        verify(audits).save(audit.capture());
        assertEquals("status=ACTIVE;baseSalary=1750905.00;salaryWithTransport=2000000.00",
                audit.getValue().getPreviousValue());
        assertEquals("status=ACTIVE;baseSalary=1750905.00;salaryWithTransport=2001000.00",
                audit.getValue().getNewValue());
    }

    @Test
    void rejectsInvalidChangesWithoutSaving() {
        ResponseStatusException forbidden = assertThrows(ResponseStatusException.class,
                () -> service.create(request(2027, "1900000.00", "2160000.00"), "analista", "ANALISTA_RIESGOS"));
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());

        when(repository.findByValidYear(2026)).thenReturn(Optional.of(wage(2026, "ACTIVE", "1750905.00", "2000000.00")));
        ResponseStatusException duplicate = assertThrows(ResponseStatusException.class,
                () -> service.create(request(2026, "1750905.00", "2000000.00"), "gerente", "GERENTE_RIESGO"));
        assertEquals(HttpStatus.CONFLICT, duplicate.getStatusCode());

        when(repository.findByValidYear(2027)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class,
                () -> service.create(request(2027, "1900000.00", "1800000.00"), "gerente", "GERENTE_RIESGO"));
        assertThrows(IllegalArgumentException.class,
                () -> service.update(2026, request(2027, "1900000.00", "2160000.00"), "gerente", "GERENTE_RIESGO"));

        verify(repository, never()).saveAndFlush(any());
        verify(audits, never()).save(any());
    }

    private static MinimumWageRequest request(int year, String base, String withTransport) {
        return new MinimumWageRequest(
                year, "ACTIVE", new BigDecimal(base), new BigDecimal(withTransport), "Decreto " + year);
    }

    private static MinimumWage wage(int year, String status, String base, String withTransport) {
        MinimumWage wage = new MinimumWage();
        wage.setValidYear(year);
        wage.setStatus(status);
        wage.setBaseSalary(new BigDecimal(base));
        wage.setSalaryWithTransport(new BigDecimal(withTransport));
        wage.setCreatedBy("SYSTEM");
        wage.setCreatedAt(Instant.parse("2025-12-30T00:00:00Z"));
        return wage;
    }
}
