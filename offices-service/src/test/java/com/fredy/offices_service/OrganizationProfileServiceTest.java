package com.fredy.offices_service;

import com.fredy.offices_service.dto.OrganizationProfileRequest;
import com.fredy.offices_service.dto.OrganizationScheduleRequest;
import com.fredy.offices_service.entity.OrganizationProfile;
import com.fredy.offices_service.repository.OrganizationProfileRepository;
import com.fredy.offices_service.service.OrganizationProfileService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrganizationProfileServiceTest {

    @Mock private OrganizationProfileRepository repository;

    @InjectMocks private OrganizationProfileService service;

    @Test
    void updateTrimsDataAuditsEditorAndReplacesSchedules() {
        OrganizationProfile profile = new OrganizationProfile();
        profile.setId(1L);
        when(repository.findTopByOrderByIdAsc()).thenReturn(Optional.of(profile));
        when(repository.save(profile)).thenReturn(profile);

        OrganizationProfile updated = service.update(request(
                List.of(schedule(1, "08:00", "17:00", true),
                        schedule(7, "00:00", "00:00", false))), "gerente");

        assertEquals("Entidad Demo S.A.", updated.getLegalName());
        assertEquals("900123456-1", updated.getNit());
        assertEquals("Contacto", updated.getTradeName());
        assertEquals("gerente", updated.getUpdatedBy());
        assertEquals(2, updated.getSchedules().size());
        assertEquals(java.time.LocalTime.of(8, 0), updated.getSchedules().getFirst().getOpeningTime());
        org.junit.jupiter.api.Assertions.assertFalse(updated.getSchedules().getLast().isActive());
    }

    @Test
    void updateRejectsDuplicatedDays() {
        OrganizationProfile profile = new OrganizationProfile();
        when(repository.findTopByOrderByIdAsc()).thenReturn(Optional.of(profile));

        assertThrows(IllegalArgumentException.class, () -> service.update(request(
                List.of(schedule(1, "08:00", "17:00", true),
                        schedule(1, "09:00", "12:00", true))), "gerente"));
    }

    @Test
    void updateRejectsClosingNotAfterOpeningForActiveDay() {
        OrganizationProfile profile = new OrganizationProfile();
        when(repository.findTopByOrderByIdAsc()).thenReturn(Optional.of(profile));

        assertThrows(IllegalArgumentException.class, () -> service.update(request(
                List.of(schedule(1, "17:00", "08:00", true))), "gerente"));
    }

    @Test
    void findProfileFailsWithoutSeed() {
        when(repository.findTopByOrderByIdAsc()).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.findProfile());

        assertEquals(org.springframework.http.HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    private OrganizationProfileRequest request(List<OrganizationScheduleRequest> schedules) {
        return new OrganizationProfileRequest(
                " Entidad Demo S.A. ", "Contacto", "900123456-1", "Calle 26 # 13-45",
                "Bogotá D.C.", "Cundinamarca", "6015550101",
                "contacto@creditofacil.co", "www.creditofacil.co", schedules);
    }

    private OrganizationScheduleRequest schedule(
            int day, String opening, String closing, boolean active) {
        return new OrganizationScheduleRequest(day, opening, closing, active);
    }
}
