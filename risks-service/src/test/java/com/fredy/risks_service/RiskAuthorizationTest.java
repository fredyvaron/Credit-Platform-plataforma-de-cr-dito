package com.fredy.risks_service;

import com.fredy.risks_service.config.SecurityConfig;
import com.fredy.risks_service.controller.RiskEvaluationController;
import com.fredy.risks_service.dto.EvaluateRiskRequest;
import com.fredy.risks_service.dto.RiskEvaluationRequest;
import com.fredy.risks_service.dto.RiskEvaluationResponse;
import com.fredy.risks_service.service.RiskEvaluationService;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = RiskEvaluationController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-with-at-least-thirty-two-bytes",
        "app.jwt.issuer=auth-service",
        "app.internal.token=" + RiskAuthorizationTest.INTERNAL_TOKEN
})
class RiskAuthorizationTest {
    static final String INTERNAL_TOKEN = "test-internal-token-with-at-least-thirty-two-bytes";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RiskEvaluationService service;

    @Test
    void rejectsRequestWithoutToken() throws Exception {
        mockMvc.perform(post("/api/risks/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(evaluationRequest()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void riskRolesCanReadEvaluations() throws Exception {
        when(service.findAll()).thenReturn(List.of());

        for (String role : List.of("ANALISTA_RIESGOS", "GERENTE_RIESGO", "AUDITOR")) {
            mockMvc.perform(get("/api/risks")
                            .with(jwt().authorities(new SimpleGrantedAuthority(role))))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void branchRolesCannotReadEvaluations() throws Exception {
        mockMvc.perform(get("/api/risks")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ASESOR_COMERCIAL"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void nonRiskAnalystCannotRegisterManualEvaluation() throws Exception {
        mockMvc.perform(post("/api/risks")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ASESOR_COMERCIAL")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"creditRequestId":1,"result":"APPROVED","reason":"Ingresos verificados con soporte"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void riskAnalystCanRegisterManualEvaluationWithIdentityFromToken() throws Exception {
        when(service.register(any(RiskEvaluationRequest.class), eq("analista-real")))
                .thenReturn(new RiskEvaluationResponse(1L, 1L, null, "APPROVED", "LOW", null, null, null, null, null, null, null, "Ingresos verificados con soporte", null));

        mockMvc.perform(post("/api/risks")
                        .with(jwt().jwt(token -> token.subject("analista-real"))
                                .authorities(new SimpleGrantedAuthority("ANALISTA_RIESGOS")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"creditRequestId":1,"result":"APPROVED","reason":"Ingresos verificados con soporte","analystName":"suplantado"}
                                """))
                .andExpect(status().isOk());

        verify(service).register(any(RiskEvaluationRequest.class), eq("analista-real"));
    }

    @Test
    void manualEvaluationWithoutReasonIsRejected() throws Exception {
        for (String body : List.of(
                """
                {"creditRequestId":1,"result":"APPROVED"}
                """,
                """
                {"creditRequestId":1,"result":"APPROVED","reason":"corto"}
                """)) {
            mockMvc.perform(post("/api/risks")
                            .with(jwt().authorities(new SimpleGrantedAuthority("ANALISTA_RIESGOS")))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest());
        }
        verify(service, never()).register(any(RiskEvaluationRequest.class), any());
    }

    @Test
    void userTokensCannotTriggerAutomaticEvaluation() throws Exception {
        for (String role : List.of("ASESOR_COMERCIAL", "ANALISTA_RIESGOS", "GERENTE_RIESGO")) {
            mockMvc.perform(post("/api/risks/evaluate")
                            .with(jwt().authorities(new SimpleGrantedAuthority(role)))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(evaluationRequest()))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void wrongInternalTokenCannotTriggerAutomaticEvaluation() throws Exception {
        mockMvc.perform(post("/api/risks/evaluate")
                        .header("X-Internal-Service-Token", "wrong-token-with-at-least-thirty-two-bytes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(evaluationRequest()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void evaluationDetailIsOnlyForInternalServices() throws Exception {
        mockMvc.perform(get("/api/risks/credit/1/evaluation")
                        .with(jwt().authorities(new SimpleGrantedAuthority("GERENTE_RIESGO"))))
                .andExpect(status().isForbidden());

        when(service.latestDetail(1L)).thenReturn(new com.fredy.risks_service.dto.RiskEvaluationDetailResponse(
                1L, 1L, 70, "RETURN_FOR_CORRECTION", "MEDIUM", 1L, 4, "GR7", 250, "SIMULATED", 36, null, List.of()));
        mockMvc.perform(get("/api/risks/credit/1/evaluation")
                        .header("X-Internal-Service-Token", INTERNAL_TOKEN))
                .andExpect(status().isOk());
    }

    @Test
    void internalEvaluationRejectsIncompletePayload() throws Exception {
        mockMvc.perform(post("/api/risks/evaluate")
                        .header("X-Internal-Service-Token", INTERNAL_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"creditRequestId":1,"requestedAmount":4000,"termMonths":12}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void internalServiceCanTriggerAutomaticEvaluation() throws Exception {
        when(service.evaluate(any(EvaluateRiskRequest.class)))
                .thenReturn(new RiskEvaluationResponse(1L, 1L, null, "APPROVED", "LOW", 1L, 60, null, 1, "GR2", 780, "SIMULATED", null, java.util.List.of()));

        mockMvc.perform(post("/api/risks/evaluate")
                        .header("X-Internal-Service-Token", INTERNAL_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(evaluationRequest()))
                .andExpect(status().isOk());
    }

    private String evaluationRequest() {
        return """
                {"creditRequestId":1,"clientSegment":"STANDARD","requestedAmount":4000,"termMonths":12,
                 "attempt":1,"clientId":1,"documentNumber":"1020304050","clientType":"PERSONA_NATURAL",
                 "birthDate":"1990-05-17","monthlyIncome":3000000}
                """;
    }
}
