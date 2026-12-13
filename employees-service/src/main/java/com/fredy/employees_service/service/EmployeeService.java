package com.fredy.employees_service.service;

import com.fredy.employees_service.client.OfficeDirectoryClient;
import com.fredy.employees_service.client.OfficeInfo;
import com.fredy.employees_service.dto.EmployeeRequest;
import com.fredy.employees_service.entity.Employee;
import com.fredy.employees_service.entity.EmployeeRole;
import com.fredy.employees_service.repository.EmployeeRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

@Service
public class EmployeeService {
    private final EmployeeRepository repository;
    private final OfficeDirectoryClient officeDirectory;

    public EmployeeService(EmployeeRepository repository, OfficeDirectoryClient officeDirectory) {
        this.repository = repository;
        this.officeDirectory = officeDirectory;
    }

    public List<Employee> findAll() { return repository.findAll(); }

    public Employee create(EmployeeRequest request) {
        validateAssignableRole(request.role());
        OfficeInfo office = officeDirectory.findById(request.officeId());
        Employee employee = new Employee();
        applyRequest(employee, request);
        employee.setOfficeCode(office.code());
        return repository.save(employee);
    }

    public Employee update(Long id, EmployeeRequest request) {
        Employee employee = findById(id);
        if (employee.getRole() != request.role()) {
            validateAssignableRole(request.role());
        }
        OfficeInfo office = officeDirectory.findById(request.officeId());
        applyRequest(employee, request);
        employee.setOfficeCode(office.code());
        return repository.save(employee);
    }

    @Transactional
    public Employee deactivate(Long id, String actor) {
        Employee employee = findById(id);
        if (!employee.isActive()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El empleado ya está dado de baja");
        }
        employee.setActive(false);
        employee.setDeactivatedBy(actor);
        employee.setDeactivatedAt(Instant.now());
        return repository.save(employee);
    }

    public Employee findById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Empleado no encontrado"));
    }

    private void applyRequest(Employee employee, EmployeeRequest request) {
        employee.setDocumentNumber(request.documentNumber().trim());
        employee.setFullName(request.fullName().trim());
        employee.setRole(request.role());
        employee.setBranchName(request.branchName() == null ? null : request.branchName().trim());
        employee.setOfficeId(request.officeId());
    }

    private void validateAssignableRole(EmployeeRole role) {
        if (role == EmployeeRole.GERENTE_RIESGO || role == EmployeeRole.ADMINISTRADOR_RRHH) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Ese rol debe asignarse por un proceso privilegiado");
        }
    }
}
