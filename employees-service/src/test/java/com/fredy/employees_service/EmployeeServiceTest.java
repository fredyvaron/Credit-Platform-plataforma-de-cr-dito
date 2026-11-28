package com.fredy.employees_service;

import com.fredy.employees_service.client.OfficeDirectoryClient;
import com.fredy.employees_service.dto.EmployeeRequest;
import com.fredy.employees_service.entity.Employee;
import com.fredy.employees_service.entity.EmployeeRole;
import com.fredy.employees_service.repository.EmployeeRepository;
import com.fredy.employees_service.service.EmployeeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EmployeeServiceTest {
    private EmployeeRepository repository;
    private EmployeeService service;

    @BeforeEach
    void setUp() {
        repository = mock(EmployeeRepository.class);
        service = new EmployeeService(repository, mock(OfficeDirectoryClient.class));
    }

    @Test
    void deactivationKeepsTheRecordAndRecordsActorAndTime() {
        Employee employee = new Employee();
        employee.setId(12L);
        employee.setRole(EmployeeRole.CAJERO);
        when(repository.findById(12L)).thenReturn(Optional.of(employee));
        when(repository.save(any(Employee.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Employee deactivated = service.deactivate(12L, "hr.admin");

        assertFalse(deactivated.isActive());
        assertEquals("hr.admin", deactivated.getDeactivatedBy());
        assertEquals(12L, deactivated.getId());
        org.junit.jupiter.api.Assertions.assertNotNull(deactivated.getDeactivatedAt());
    }

    @Test
    void cannotAssignRiskManagerRoleThroughEmployeeAdministration() {
        EmployeeRequest request = new EmployeeRequest(
                "DOC-12", "Empleado", EmployeeRole.GERENTE_RIESGO, "Central", 1L);
        assertThrows(ResponseStatusException.class, () -> service.create(request));
    }
}
