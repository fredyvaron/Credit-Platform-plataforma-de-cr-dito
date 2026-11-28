package com.fredy.employees_service.controller;

import com.fredy.employees_service.dto.EmployeeRequest;
import com.fredy.employees_service.dto.EmployeeResponse;
import com.fredy.employees_service.service.EmployeeService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/employees")
public class EmployeeController {
    private final EmployeeService service;

    public EmployeeController(EmployeeService service) { this.service = service; }

    @GetMapping
    public List<EmployeeResponse> getAll() {
        return service.findAll().stream().map(EmployeeResponse::from).toList();
    }

    @PostMapping
    public EmployeeResponse create(@Valid @RequestBody EmployeeRequest request) {
        return EmployeeResponse.from(service.create(request));
    }

    @PutMapping("/{id}")
    public EmployeeResponse update(
            @PathVariable Long id,
            @Valid @RequestBody EmployeeRequest request) {
        return EmployeeResponse.from(service.update(id, request));
    }

    @PostMapping("/{id}/deactivate")
    public EmployeeResponse deactivate(@PathVariable Long id, Authentication authentication) {
        return EmployeeResponse.from(service.deactivate(id, authentication.getName()));
    }
}
