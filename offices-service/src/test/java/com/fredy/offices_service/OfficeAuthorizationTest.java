package com.fredy.offices_service;

import com.fredy.offices_service.config.SecurityConfig;
import com.fredy.offices_service.controller.OfficeController;
import com.fredy.offices_service.dto.OfficeRequest;
import com.fredy.offices_service.dto.OrganizationProfileRequest;
import com.fredy.offices_service.dto.OrganizationScheduleRequest;
import com.fredy.offices_service.entity.Office;
import com.fredy.offices_service.entity.OrganizationProfile;
import com.fredy.offices_service.service.OfficeService;
import com.fredy.offices_service.service.OrganizationProfileService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = OfficeController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-with-at-least-thirty-two-bytes",
        "app.jwt.issuer=auth-service"
})
class OfficeAuthorizationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OfficeService service;

    @MockitoBean
    private OrganizationProfileService organizationService;

    @Test
    void rejectsRequestWithoutToken() throws Exception {
        mockMvc.perform(get("/api/offices")).andExpect(status().isUnauthorized());
    }

    @Test
    void authenticatedUserCanRead() throws Exception {
        when(service.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/api/offices")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ASESOR_COMERCIAL"))))
                .andExpect(status().isOk());
    }

    @Test
    void nonRiskManagerCannotCreate() throws Exception {
        mockMvc.perform(post("/api/offices")
                        .with(jwt().authorities(new SimpleGrantedAuthority("GERENTE_SUCURSAL")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validOffice()))
                .andExpect(status().isForbidden());
    }

    @Test
    void riskManagerCanCreate() throws Exception {
        when(service.create(any(OfficeRequest.class))).thenReturn(new Office());

        mockMvc.perform(post("/api/offices")
                        .with(jwt().authorities(new SimpleGrantedAuthority("GERENTE_RIESGO")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validOffice()))
                .andExpect(status().isOk());
    }

    @Test
    void rejectsInvalidOffice() throws Exception {
        mockMvc.perform(post("/api/offices")
                        .with(jwt().authorities(new SimpleGrantedAuthority("GERENTE_RIESGO")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"X\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void authenticatedUserCanReadOrganizationProfile() throws Exception {
        when(organizationService.findProfile()).thenReturn(new OrganizationProfile());

        mockMvc.perform(get("/api/offices/organization-profile")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ASESOR_COMERCIAL"))))
                .andExpect(status().isOk());
    }

    @Test
    void analystCannotUpdateOrganizationProfile() throws Exception {
        mockMvc.perform(put("/api/offices/organization-profile")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ANALISTA_RIESGOS")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validOrganizationProfile()))
                .andExpect(status().isForbidden());
    }

    @Test
    void riskManagerCanUpdateOrganizationProfile() throws Exception {
        when(organizationService.update(any(OrganizationProfileRequest.class), any()))
                .thenReturn(new OrganizationProfile());

        mockMvc.perform(put("/api/offices/organization-profile")
                        .with(jwt().authorities(new SimpleGrantedAuthority("GERENTE_RIESGO")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validOrganizationProfile()))
                .andExpect(status().isOk());
    }

    @Test
    void branchManagerCanUpdateOrganizationProfile() throws Exception {
        when(organizationService.update(any(OrganizationProfileRequest.class), any()))
                .thenReturn(new OrganizationProfile());

        mockMvc.perform(put("/api/offices/organization-profile")
                        .with(jwt().authorities(new SimpleGrantedAuthority("GERENTE_SUCURSAL")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validOrganizationProfile()))
                .andExpect(status().isOk());
    }

    @Test
    void rejectsInvalidOrganizationProfile() throws Exception {
        mockMvc.perform(put("/api/offices/organization-profile")
                        .with(jwt().authorities(new SimpleGrantedAuthority("GERENTE_RIESGO")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"legalName\":\"\",\"nit\":\"invalid\",\"schedules\":[]}"))
                .andExpect(status().isBadRequest());
    }

    private String validOffice() {
        return """
                {"code":"CENTRAL","name":"Central","address":"Calle 1","phone":"6010000001",
                 "municipality":"Bogota","department":"Cundinamarca","daneCode":"11001",
                 "managerName":"Gerente","riskLevel":"MEDIUM"}
                """;
    }

    private String validOrganizationProfile() {
        return """
                {"legalName":"Entidad Demo S.A.","tradeName":"Demo","nit":"900123456-1",
                 "address":"Calle 1","municipality":"Bogota","department":"Cundinamarca",
                 "phone":"6010000001","email":"contacto@example.com","website":"example.com",
                 "schedules":[{"dayOfWeek":1,"openingTime":"08:00","closingTime":"17:00","active":true}]}
                """;
    }
}
