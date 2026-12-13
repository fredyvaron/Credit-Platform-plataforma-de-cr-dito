package com.fredy.employees_service.controller;

import com.fredy.employees_service.dto.EmployeeResponse;
import com.fredy.employees_service.service.EmployeeService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/internal/employees")
public class InternalEmployeeController {
    private final EmployeeService service;

    public InternalEmployeeController(EmployeeService service) {
        this.service = service;
    }

    @GetMapping("/{id}")
    public EmployeeResponse getById(@PathVariable Long id) {
        return EmployeeResponse.from(service.findById(id));
    }
}
