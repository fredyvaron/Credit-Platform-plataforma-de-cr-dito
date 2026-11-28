package com.fredy.clients_service;

import com.fredy.clients_service.config.SecurityConfig;
import com.fredy.clients_service.controller.ClientController;
import com.fredy.clients_service.dto.ClientContactRequest;
import com.fredy.clients_service.dto.ClientRequest;
import com.fredy.clients_service.dto.ClientSegmentRequest;
import com.fredy.clients_service.entity.Client;
import com.fredy.clients_service.entity.ClientSegment;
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

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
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
        when(service.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/api/clients")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ASESOR_COMERCIAL"))))
                .andExpect(status().isOk());
    }

    @Test
    void nonSalesUserCannotCreate() throws Exception {
        mockMvc.perform(post("/api/clients")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ANALISTA_CREDITO")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validClient()))
                .andExpect(status().isForbidden());
    }

    @Test
    void salesUserCanCreate() throws Exception {
        when(service.create(any(ClientRequest.class))).thenReturn(new Client());

        mockMvc.perform(post("/api/clients")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ASESOR_COMERCIAL")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validClient()))
                .andExpect(status().isOk());
    }

    @Test
    void salesUserCanUpdateOnlyContactFields() throws Exception {
        when(service.updateContact(org.mockito.ArgumentMatchers.eq(1L), any(ClientContactRequest.class)))
                .thenReturn(new Client());

        mockMvc.perform(put("/api/clients/1/contact")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ASESOR_COMERCIAL")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"cliente@example.com","phone":"3005550101","segment":"VIP","officeId":999}
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void nonSalesUserCannotUpdateContact() throws Exception {
        mockMvc.perform(put("/api/clients/1/contact")
                        .with(jwt().authorities(new SimpleGrantedAuthority("GERENTE_RIESGO")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"cliente@example.com","phone":"3005550101"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void onlyRiskManagerCanChangeSegmentWithReason() throws Exception {
        when(service.updateSegment(
                org.mockito.ArgumentMatchers.eq(1L),
                any(ClientSegmentRequest.class),
                org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(new Client());

        mockMvc.perform(patch("/api/clients/1/segment")
                        .with(jwt().authorities(new SimpleGrantedAuthority("GERENTE_RIESGO")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"segment":"VIP","reason":"Clasificación validada"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/clients/1/segment")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ASESOR_COMERCIAL")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"segment":"VIP","reason":"Intento no autorizado"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectsSegmentChangeWithoutReasonOrWithUnknownValue() throws Exception {
        mockMvc.perform(patch("/api/clients/1/segment")
                        .with(jwt().authorities(new SimpleGrantedAuthority("GERENTE_RIESGO")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"segment":"VIP"}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/clients/1/segment")
                        .with(jwt().authorities(new SimpleGrantedAuthority("GERENTE_RIESGO")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"segment":"PYME","reason":"Valor libre no permitido"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyRiskManagerAndAuditorCanReadSegmentHistory() throws Exception {
        when(service.segmentHistory(1L)).thenReturn(List.of());

        mockMvc.perform(get("/api/clients/1/segment/audit")
                        .with(jwt().authorities(new SimpleGrantedAuthority("AUDITOR"))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/clients/1/segment/audit")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ASESOR_COMERCIAL"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectsInvalidClientPayload() throws Exception {
        mockMvc.perform(post("/api/clients")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ASESOR_COMERCIAL")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    private String validClient() {
        return """
                {"documentNumber":"123456","fullName":"Cliente Prueba","officeId":1}
                """;
    }
}
