package com.fredy.offices_service.service;

import com.fredy.offices_service.dto.OfficeRequest;
import com.fredy.offices_service.entity.Office;
import com.fredy.offices_service.repository.OfficeRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class OfficeService {
    private final OfficeRepository repository;

    public OfficeService(OfficeRepository repository) {
        this.repository = repository;
    }

    public List<Office> findAll() {
        return repository.findAll();
    }

    public Office findById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Oficina no encontrada"));
    }

    @Transactional
    public Office create(OfficeRequest request) {
        if (repository.existsByCode(request.code())) {
            throw new IllegalStateException("Ya existe una oficina con el codigo " + request.code());
        }
        Office office = new Office();
        apply(office, request);
        return repository.save(office);
    }

    @Transactional
    public Office update(Long id, OfficeRequest request) {
        Office office = findById(id);
        if (!office.getCode().equals(request.code()) && repository.existsByCode(request.code())) {
            throw new IllegalStateException("Ya existe una oficina con el codigo " + request.code());
        }
        apply(office, request);
        return repository.save(office);
    }

    private void apply(Office office, OfficeRequest request) {
        office.setCode(request.code());
        office.setName(request.name());
        office.setAddress(request.address());
        office.setPhone(request.phone());
        office.setMunicipality(request.municipality());
        office.setDepartment(request.department());
        office.setDaneCode(request.daneCode());
        office.setManagerName(request.managerName());
        office.setRiskLevel(request.riskLevel());
    }
}
