package com.fredy.policies_service;

import com.fredy.policies_service.config.SecurityConfig;
import com.fredy.policies_service.controller.ReferenceDataController;
import com.fredy.policies_service.service.MinimumWageService;
import com.fredy.policies_service.service.RiskGroupService;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ReferenceDataController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-with-at-least-thirty-two-bytes",
        "app.jwt.issuer=auth-service",
        "app.internal.token=test-internal-token-with-at-least-thirty-two-bytes"
})
class ReferenceDataAuthorizationTest {
    private static final String WAGE = """
            {"validYear":2027,"status":"ACTIVE","baseSalary":1900000,"salaryWithTransport":2160000,"changeReason":"Decreto"}
            """;
    private static final String GROUPS = """
            {"groups":[{"code":"GR0","name":"Sin historial","minScore":0,"maxScore":999,"riskLevel":"HIGH","decision":"MANUAL_REVIEW"}],"changeReason":"Ajuste"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MinimumWageService minimumWages;

    @MockitoBean
    private RiskGroupService riskGroups;

    @MockitoBean
    private com.fredy.policies_service.service.PolicyVariableService variables;

    private static final String VARIABLE = """
            {"code":"LOAN_TO_INCOME","label":"Monto sobre ingreso","expression":"REQUESTED_AMOUNT / MONTHLY_INCOME","stages":["ANALYSIS"],"changeReason":"Nueva"}
            """;

    @Test
    void riskRolesAndAuditorCanReadReferenceData() throws Exception {
        when(minimumWages.findAll()).thenReturn(List.of());
        when(minimumWages.audit(2026)).thenReturn(List.of());
        when(riskGroups.findAll()).thenReturn(List.of());
        when(riskGroups.audit()).thenReturn(List.of());

        for (String role : List.of("GERENTE_RIESGO", "ANALISTA_RIESGOS", "AUDITOR")) {
            for (String path : List.of(
                    "/api/policies/minimum-wages",
                    "/api/policies/minimum-wages/2026/audit",
                    "/api/policies/risk-groups",
                    "/api/policies/risk-groups/audit")) {
                mockMvc.perform(get(path).with(jwt().authorities(new SimpleGrantedAuthority(role))))
                        .andExpect(status().isOk());
            }
        }
    }

    @Test
    void branchRolesCannotReadReferenceData() throws Exception {
        mockMvc.perform(get("/api/policies/minimum-wages")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ASESOR_COMERCIAL"))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/policies/risk-groups"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void onlyRiskManagerCanChangeReferenceData() throws Exception {
        for (String role : List.of("ANALISTA_RIESGOS", "AUDITOR", "ASESOR_COMERCIAL")) {
            mockMvc.perform(post("/api/policies/minimum-wages")
                            .with(jwt().authorities(new SimpleGrantedAuthority(role)))
                            .contentType(MediaType.APPLICATION_JSON).content(WAGE))
                    .andExpect(status().isForbidden());
            mockMvc.perform(put("/api/policies/minimum-wages/2027")
                            .with(jwt().authorities(new SimpleGrantedAuthority(role)))
                            .contentType(MediaType.APPLICATION_JSON).content(WAGE))
                    .andExpect(status().isForbidden());
            mockMvc.perform(put("/api/policies/risk-groups")
                            .with(jwt().authorities(new SimpleGrantedAuthority(role)))
                            .contentType(MediaType.APPLICATION_JSON).content(GROUPS))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void riskManagerChangesUseActorAndRoleFromToken() throws Exception {
        when(riskGroups.replaceAll(any(), eq("gerente"), eq("GERENTE_RIESGO"))).thenReturn(List.of());

        mockMvc.perform(put("/api/policies/risk-groups")
                        .with(jwt().jwt(token -> token.subject("gerente"))
                                .authorities(new SimpleGrantedAuthority("GERENTE_RIESGO")))
                        .contentType(MediaType.APPLICATION_JSON).content(GROUPS))
                .andExpect(status().isOk());

        verify(riskGroups).replaceAll(any(), eq("gerente"), eq("GERENTE_RIESGO"));
    }

    @Test
    void rejectsInvalidPayloads() throws Exception {
        mockMvc.perform(post("/api/policies/minimum-wages")
                        .with(jwt().authorities(new SimpleGrantedAuthority("GERENTE_RIESGO")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"validYear":1999,"status":"OTRO","baseSalary":0,"salaryWithTransport":1}
                                """))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/policies/risk-groups")
                        .with(jwt().authorities(new SimpleGrantedAuthority("GERENTE_RIESGO")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"groups":[{"code":"X1","name":"","minScore":-1,"maxScore":1000}],"changeReason":"x"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyRiskManagerCanWriteVariablesAndReadersSeeTheirHistory() throws Exception {
        when(variables.history("LOAN_TO_INCOME")).thenReturn(List.of());
        for (String role : List.of("ANALISTA_RIESGOS", "AUDITOR", "ASESOR_COMERCIAL")) {
            var authority = jwt().authorities(new SimpleGrantedAuthority(role));
            mockMvc.perform(post("/api/policies/variables").with(authority)
                            .contentType(MediaType.APPLICATION_JSON).content(VARIABLE))
                    .andExpect(status().isForbidden());
            mockMvc.perform(put("/api/policies/variables/LOAN_TO_INCOME").with(authority)
                            .contentType(MediaType.APPLICATION_JSON).content(VARIABLE))
                    .andExpect(status().isForbidden());
            mockMvc.perform(delete("/api/policies/variables/LOAN_TO_INCOME").with(authority)
                            .contentType(MediaType.APPLICATION_JSON).content("{\"changeReason\":\"x\"}"))
                    .andExpect(status().isForbidden());
        }
        for (String role : List.of("GERENTE_RIESGO", "ANALISTA_RIESGOS", "AUDITOR")) {
            mockMvc.perform(get("/api/policies/variables/LOAN_TO_INCOME/audit")
                            .with(jwt().authorities(new SimpleGrantedAuthority(role))))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void variableWritesUseTokenIdentityAndMapConflicts() throws Exception {
        var variable = new com.fredy.policies_service.entity.PolicyVariable("LOAN_TO_INCOME", "Monto", "NUMBER");
        when(variables.create(any(), eq("riesgo"), eq("GERENTE_RIESGO"))).thenReturn(variable);
        when(variables.delete("LOAN_TO_INCOME", "Sin uso", "riesgo", "GERENTE_RIESGO")).thenReturn(null);
        when(variables.delete("PAYMENT_RATIO", "Sin uso", "riesgo", "GERENTE_RIESGO"))
                .thenThrow(new IllegalStateException("La política vigente usa PAYMENT_RATIO"));
        var riskManager = jwt().jwt(token -> token.subject("riesgo"))
                .authorities(new SimpleGrantedAuthority("GERENTE_RIESGO"));

        mockMvc.perform(post("/api/policies/variables").with(riskManager)
                        .contentType(MediaType.APPLICATION_JSON).content(VARIABLE))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/policies/variables/LOAN_TO_INCOME").with(riskManager)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"changeReason\":\"Sin uso\"}"))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/policies/variables/PAYMENT_RATIO").with(riskManager)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"changeReason\":\"Sin uso\"}"))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/policies/variables").with(riskManager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"bad code\",\"label\":\"\",\"stages\":[],\"changeReason\":\"x\"}"))
                .andExpect(status().isBadRequest());
    }
}
