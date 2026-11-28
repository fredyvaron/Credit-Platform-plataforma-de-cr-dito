package com.fredy.offices_service.dto;

import com.fredy.offices_service.entity.Office;
import com.fredy.offices_service.entity.OfficeRiskLevel;

public record OfficeResponse(
        Long id,
        String code,
        String name,
        String address,
        String phone,
        String municipality,
        String department,
        String daneCode,
        String managerName,
        OfficeRiskLevel riskLevel) {

    public static OfficeResponse from(Office office) {
        return new OfficeResponse(
                office.getId(),
                office.getCode(),
                office.getName(),
                office.getAddress(),
                office.getPhone(),
                office.getMunicipality(),
                office.getDepartment(),
                office.getDaneCode(),
                office.getManagerName(),
                office.getRiskLevel());
    }
}
