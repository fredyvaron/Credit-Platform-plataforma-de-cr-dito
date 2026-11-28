package com.fredy.offices_service.dto;

import com.fredy.offices_service.entity.OrganizationSchedule;

public record OrganizationScheduleResponse(
        Integer dayOfWeek,
        String openingTime,
        String closingTime,
        boolean active) {

    public static OrganizationScheduleResponse from(OrganizationSchedule schedule) {
        return new OrganizationScheduleResponse(
                schedule.getDayOfWeek(),
                schedule.getOpeningTime().toString(),
                schedule.getClosingTime().toString(),
                schedule.isActive());
    }
}
