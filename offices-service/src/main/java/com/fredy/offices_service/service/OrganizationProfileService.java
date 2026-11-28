package com.fredy.offices_service.service;

import com.fredy.offices_service.dto.OrganizationProfileRequest;
import com.fredy.offices_service.entity.OrganizationProfile;
import com.fredy.offices_service.entity.OrganizationSchedule;
import com.fredy.offices_service.repository.OrganizationProfileRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.Set;

@Service
public class OrganizationProfileService {
    private final OrganizationProfileRepository repository;

    public OrganizationProfileService(OrganizationProfileRepository repository) {
        this.repository = repository;
    }

    public OrganizationProfile findProfile() {
        return repository.findTopByOrderByIdAsc()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Perfil de la entidad no encontrado"));
    }

    @Transactional
    public OrganizationProfile update(OrganizationProfileRequest request, String updatedBy) {
        OrganizationProfile profile = findProfile();
        profile.setLegalName(request.legalName().trim());
        profile.setTradeName(trimOrNull(request.tradeName()));
        profile.setNit(request.nit().trim());
        profile.setAddress(request.address().trim());
        profile.setMunicipality(request.municipality().trim());
        profile.setDepartment(request.department().trim());
        profile.setPhone(trimOrNull(request.phone()));
        profile.setEmail(trimOrNull(request.email()));
        profile.setWebsite(trimOrNull(request.website()));
        profile.setUpdatedBy(updatedBy);
        profile.setUpdatedAt(Instant.now());
        applySchedules(profile, request);
        return repository.save(profile);
    }

    private void applySchedules(OrganizationProfile profile, OrganizationProfileRequest request) {
        Set<Integer> seenDays = new HashSet<>();
        profile.getSchedules().clear();
        request.schedules().forEach(schedule -> {
            if (!seenDays.add(schedule.dayOfWeek())) {
                throw new IllegalArgumentException(
                        "Cada día de la semana solo puede tener un horario");
            }
            LocalTime opening = LocalTime.parse(schedule.openingTime());
            LocalTime closing = LocalTime.parse(schedule.closingTime());
            if (schedule.active() && !closing.isAfter(opening)) {
                throw new IllegalArgumentException(
                        "La hora de cierre debe ser posterior a la de apertura");
            }
            OrganizationSchedule entity = new OrganizationSchedule();
            entity.setProfile(profile);
            entity.setDayOfWeek(schedule.dayOfWeek());
            entity.setOpeningTime(opening);
            entity.setClosingTime(closing);
            entity.setActive(schedule.active());
            profile.getSchedules().add(entity);
        });
    }

    private String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
