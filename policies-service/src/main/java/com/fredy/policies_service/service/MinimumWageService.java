package com.fredy.policies_service.service;

import com.fredy.policies_service.dto.MinimumWageRequest;
import com.fredy.policies_service.entity.MinimumWage;
import com.fredy.policies_service.entity.ReferenceAuditEvent;
import com.fredy.policies_service.repository.MinimumWageRepository;
import com.fredy.policies_service.repository.ReferenceAuditRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
public class MinimumWageService {
    public static final String AUDIT_TYPE = "MINIMUM_WAGE";
    private static final ZoneId COLOMBIA = ZoneId.of("America/Bogota");

    private final MinimumWageRepository repository;
    private final ReferenceAuditRepository auditRepository;
    private final Clock clock;

    public MinimumWageService(
            MinimumWageRepository repository,
            ReferenceAuditRepository auditRepository,
            Clock clock) {
        this.repository = repository;
        this.auditRepository = auditRepository;
        this.clock = clock;
    }

    public List<MinimumWage> findAll() {
        return repository.findAllByOrderByValidYearDesc();
    }

    public List<ReferenceAuditEvent> audit(int year) {
        return auditRepository.findByEntityTypeAndEntityKeyOrderByCreatedAtDescIdDesc(
                AUDIT_TYPE, String.valueOf(year));
    }

    /** Salario mínimo (sin auxilio de transporte) vigente para el año en curso en Colombia. */
    public BigDecimal currentBaseSalary() {
        int year = currentYear();
        return repository.findByValidYear(year)
                .filter(wage -> "ACTIVE".equals(wage.getStatus()))
                .map(MinimumWage::getBaseSalary)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "No hay un salario mínimo activo registrado para " + year));
    }

    public int currentYear() {
        return LocalDate.now(clock.withZone(COLOMBIA)).getYear();
    }

    @Transactional
    public MinimumWage create(MinimumWageRequest request, String actor, String role) {
        RiskManagerAccess.require(role);
        if (repository.findByValidYear(request.validYear()).isPresent()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Ya existe un salario mínimo para " + request.validYear());
        }
        MinimumWage wage = new MinimumWage();
        wage.setValidYear(request.validYear());
        apply(wage, request);
        wage.setCreatedBy(actor);
        wage.setCreatedAt(Instant.now(clock));
        MinimumWage saved = repository.saveAndFlush(wage);
        recordAudit(saved, "CREATED", actor, request.changeReason(), null);
        return saved;
    }

    @Transactional
    public MinimumWage update(int year, MinimumWageRequest request, String actor, String role) {
        RiskManagerAccess.require(role);
        if (request.validYear() != year) {
            throw new IllegalArgumentException("El año del cuerpo no coincide con el de la ruta");
        }
        MinimumWage wage = repository.findByValidYear(year)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No existe salario mínimo para " + year));
        String previous = wage.describe();
        apply(wage, request);
        wage.setUpdatedBy(actor);
        wage.setUpdatedAt(Instant.now(clock));
        MinimumWage saved = repository.saveAndFlush(wage);
        recordAudit(saved, "UPDATED", actor, request.changeReason(), previous);
        return saved;
    }

    private void apply(MinimumWage wage, MinimumWageRequest request) {
        if (request.salaryWithTransport().compareTo(request.baseSalary()) < 0) {
            throw new IllegalArgumentException(
                    "El salario con auxilio de transporte no puede ser menor que el salario mínimo");
        }
        wage.setStatus(request.status());
        wage.setBaseSalary(request.baseSalary());
        wage.setSalaryWithTransport(request.salaryWithTransport());
    }

    private void recordAudit(
            MinimumWage wage, String action, String actor, String reason, String previous) {
        auditRepository.save(new ReferenceAuditEvent(
                AUDIT_TYPE,
                String.valueOf(wage.getValidYear()),
                action,
                actor,
                reason.trim(),
                previous,
                wage.describe(),
                Instant.now(clock)));
    }
}
