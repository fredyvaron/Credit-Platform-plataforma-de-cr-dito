package com.fredy.policies_service.dto;

import com.fredy.policies_service.entity.MinimumWage;

import java.math.BigDecimal;
import java.time.Instant;

public record MinimumWageResponse(
        Long id,
        Integer validYear,
        String status,
        BigDecimal baseSalary,
        BigDecimal salaryWithTransport,
        String createdBy,
        Instant createdAt,
        String updatedBy,
        Instant updatedAt) {

    public static MinimumWageResponse from(MinimumWage wage) {
        return new MinimumWageResponse(
                wage.getId(),
                wage.getValidYear(),
                wage.getStatus(),
                wage.getBaseSalary(),
                wage.getSalaryWithTransport(),
                wage.getCreatedBy(),
                wage.getCreatedAt(),
                wage.getUpdatedBy(),
                wage.getUpdatedAt());
    }
}
