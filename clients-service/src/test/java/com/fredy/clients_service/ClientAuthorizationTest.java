package com.fredy.clients_service;

import com.fredy.clients_service.config.SecurityConfig;
import com.fredy.clients_service.controller.ClientController;
import com.fredy.clients_service.dto.ClientContactRequest;
import com.fredy.clients_service.dto.ClientRequest;
import com.fredy.clients_service.dto.ClientSegmentRequest;
import com.fredy.clients_service.entity.Client;
import com.fredy.clients_service.service.ClientService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ClientController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-with-at-least-thirty-two-bytes",
        "app.jwt.issuer=auth-service"
})
class ClientAuthorizationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ClientService service;

    @Test
    void rejectsRequestWithoutToken() throws Exception {
        mockMvc.perform(get("/api/clients")).andExpect(status().isUnauthorized());
    }

    @Test
    void authenticatedUserCanRead() throws Exception {
        when(service.findAll(anyString(), any())).thenReturn(List.of());

        mockMvc.perform(get("/api/clients").with(jwtFor("ASESOR_COMERCIAL")))
                .andExpect(status().isOk());
    }

    @Test
    void humanResourcesCannotReadClients() throws Exception {
        mockMvc.perform(get("/api/clients").with(jwtFor("ADMINISTRADOR_RRHH")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/clients/1").with(jwtFor("ADMINISTRADOR_RRHH")))
                .andExpect(status().isForbidden());
    }

    @Test
    void auditorCanReadClients() throws Exception {
        when(service.findAll(anyString(), any())).thenReturn(List.of());

        mockMvc.perform(get("/api/clients").with(jwtFor("AUDITOR")))
                .andExpect(status().isOk());
    }

    @Test
    void nonSalesUserCannotCreate() throws Exception {
        mockMvc.perform(post("/api/clients")
                        .with(jwtFor("ANALISTA_CREDITO"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validClient()))
                .andExpect(status().isForbidden());
    }

    @Test
    void salesUserCanCreate() throws Exception {
        when(service.create(any(ClientRequest.class), anyString(), any())).thenReturn(new Client());

        mockMvc.perform(post("/api/clients")
                        .with(jwtFor("ASESOR_COMERCIAL"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validClient()))
                .andExpect(status().isOk());
    }

    @Test
    void salesUserCanUpdateOnlyContactFields() throws Exception {
        when(service.updateContact(eq(1L), any(ClientContactRequest.class), anyString(), any()))
                .thenReturn(new Client());

        mockMvc.perform(put("/api/clients/1/contact")
                        .with(jwtFor("ASESOR_COMERCIAL"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"cliente@example.com","phone":"3005550101","segment":"VIP","officeId":999}
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void nonSalesUserCannotUpdateContact() throws Exception {
        mockMvc.perform(put("/api/clients/1/contact")
                        .with(jwtFor("GERENTE_RIESGO"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"cliente@example.com","phone":"3005550101"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void onlyRiskManagerCanChangeSegmentWithReason() throws Exception {
        when(service.updateSegment(
                eq(1L), any(ClientSegmentRequest.class), anyString(), anyString(), any()))
                .thenReturn(new Client());

        mockMvc.perform(patch("/api/clients/1/segment")
                        .with(jwtFor("GERENTE_RIESGO"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"segment":"VIP","reason":"Clasificación validada"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/clients/1/segment")
                        .with(jwtFor("ASESOR_COMERCIAL"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"segment":"VIP","reason":"Intento no autorizado"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectsSegmentChangeWithoutReasonOrWithUnknownValue() throws Exception {
        mockMvc.perform(patch("/api/clients/1/segment")
                        .with(jwtFor("GERENTE_RIESGO"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"segment":"VIP"}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/clients/1/segment")
                        .with(jwtFor("GERENTE_RIESGO"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"segment":"PYME","reason":"Valor libre no permitido"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyRiskManagerAndAuditorCanReadSegmentHistory() throws Exception {
        when(service.segmentHistory(eq(1L), anyString(), any())).thenReturn(List.of());

        mockMvc.perform(get("/api/clients/1/segment/audit").with(jwtFor("AUDITOR")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/clients/1/segment/audit").with(jwtFor("ASESOR_COMERCIAL")))
                .andExpect(status().isForbidden());
    }

    @Test
    void onlyRiskManagerAndAuditorCanListIdentityReviewCandidates() throws Exception {
        when(service.identityReviewCandidates(anyString(), any())).thenReturn(List.of());

        for (String role : List.of("GERENTE_RIESGO", "AUDITOR")) {
            mockMvc.perform(get("/api/clients/identity/review-candidates").with(jwtFor(role)))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(get("/api/clients/identity/review-candidates")
                        .with(jwtFor("ASESOR_COMERCIAL")))
                .andExpect(status().isForbidden());
    }

    @Test
    void onlyRiskManagerCanMoveClientToAnotherOffice() throws Exception {
        Client moved = new Client();
        moved.setId(1L);
        moved.setOfficeId(2L);
        when(service.changeOffice(eq(1L), any(), anyString(), anyString(), any())).thenReturn(moved);
        String body = "{\"officeId\":2,\"reason\":\"Cambio de residencia\"}";

        mockMvc.perform(patch("/api/clients/1/office")
                        .with(jwtFor("GERENTE_RIESGO"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/clients/1/office")
                        .with(jwtFor("ASESOR_COMERCIAL"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/clients/1/office")
                        .with(jwtFor("GERENTE_RIESGO"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"officeId\":2}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsClientWithoutTypeOrWithFutureBirthDate() throws Exception {
        for (String body : List.of(
                "{\"documentNumber\":\"1\",\"fullName\":\"A\",\"officeId\":1,\"birthDate\":\"1990-01-01\"}",
                "{\"documentNumber\":\"1\",\"fullName\":\"A\",\"officeId\":1,\"birthDate\":\"2999-01-01\",\"clientType\":\"PERSONA_NATURAL\"}")) {
            mockMvc.perform(post("/api/clients")
                            .with(jwtFor("ASESOR_COMERCIAL"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void onlySalesUserCanRegisterBirthDate() throws Exception {
        String body = "{\"birthDate\":\"1990-05-17\"}";
        mockMvc.perform(put("/api/clients/1/birth-date")
                        .with(jwtFor("CAJERO"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());

        when(service.registerBirthDate(any(), any(), anyString(), any())).thenReturn(new Client());
        mockMvc.perform(put("/api/clients/1/birth-date")
                        .with(jwtFor("ASESOR_COMERCIAL"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
    }

    @Test
    void onlyRiskManagerCanCorrectIdentity() throws Exception {
        String body = "{\"clientType\":\"PERSONA_NATURAL\",\"birthDate\":\"1985-01-02\",\"reason\":\"Error\"}";
        for (String role : List.of("ASESOR_COMERCIAL", "ANALISTA_RIESGOS", "AUDITOR")) {
            mockMvc.perform(patch("/api/clients/1/identity")
                            .with(jwtFor(role))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());
        }
        when(service.correctIdentity(any(), any(), anyString(), anyString(), any())).thenReturn(new Client());
        mockMvc.perform(patch("/api/clients/1/identity")
                        .with(jwtFor("GERENTE_RIESGO"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/clients/1/identity")
                        .with(jwtFor("GERENTE_RIESGO"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clientType\":\"PERSONA_NATURAL\",\"birthDate\":\"1985-01-02\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsInvalidClientPayload() throws Exception {
        mockMvc.perform(post("/api/clients")
                        .with(jwtFor("ASESOR_COMERCIAL"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    private RequestPostProcessor jwtFor(String role) {
        return jwt()
                .authorities(new SimpleGrantedAuthority(role))
                .jwt(builder -> builder
                        .claim("role", role)
                        .claim("officeId", 1L));
    }

    private String validClient() {
        return """
                {"documentNumber":"123456","fullName":"Cliente Prueba","officeId":1,"birthDate":"1990-05-17","clientType":"PERSONA_NATURAL"}
                """;
    }
}
