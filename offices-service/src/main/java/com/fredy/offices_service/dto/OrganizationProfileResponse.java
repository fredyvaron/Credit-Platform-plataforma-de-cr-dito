package com.fredy.offices_service.dto;

import com.fredy.offices_service.entity.OrganizationProfile;

import java.time.Instant;
import java.util.List;

public record OrganizationProfileResponse(
        Long id,
        String legalName,
        String tradeName,
        String nit,
        String address,
        String municipality,
        String department,
        String phone,
        String email,
        String website,
        String updatedBy,
        Instant updatedAt,
        List<OrganizationScheduleResponse> schedules) {

    public static OrganizationProfileResponse from(OrganizationProfile profile) {
        return new OrganizationProfileResponse(
                profile.getId(),
                profile.getLegalName(),
                profile.getTradeName(),
                profile.getNit(),
                profile.getAddress(),
                profile.getMunicipality(),
                profile.getDepartment(),
                profile.getPhone(),
                profile.getEmail(),
                profile.getWebsite(),
                profile.getUpdatedBy(),
                profile.getUpdatedAt(),
                profile.getSchedules().stream()
                        .map(OrganizationScheduleResponse::from)
                        .toList());
    }
}
