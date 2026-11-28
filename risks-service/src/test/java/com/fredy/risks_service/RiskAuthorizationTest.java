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
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = RiskEvaluationController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-with-at-least-thirty-two-bytes",
        "app.jwt.issuer=auth-service"
})
class RiskAuthorizationTest {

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
    void authenticatedUserCanRead() throws Exception {
        when(service.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/api/risks")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ASESOR_COMERCIAL"))))
                .andExpect(status().isOk());
    }

    @Test
    void nonRiskAnalystCannotRegisterManualEvaluation() throws Exception {
        mockMvc.perform(post("/api/risks")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ASESOR_COMERCIAL")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"creditRequestId":1,"score":80,"result":"APPROVED","analystName":"analista"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void riskAnalystCanRegisterManualEvaluation() throws Exception {
        when(service.register(any(RiskEvaluationRequest.class)))
                .thenReturn(new RiskEvaluationResponse(1L, 1L, 80, "APPROVED", "LOW", null, null, null));

        mockMvc.perform(post("/api/risks")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ANALISTA_RIESGOS")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"creditRequestId":1,"score":80,"result":"APPROVED","analystName":"analista"}
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void salesUserCanTriggerAutomaticEvaluation() throws Exception {
        when(service.evaluate(any(EvaluateRiskRequest.class)))
                .thenReturn(new RiskEvaluationResponse(1L, 1L, 85, "APPROVED", "LOW", 1L, 60, null));

        mockMvc.perform(post("/api/risks/evaluate")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ASESOR_COMERCIAL")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(evaluationRequest()))
                .andExpect(status().isOk());
    }

    private String evaluationRequest() {
        return """
                {"creditRequestId":1,"clientSegment":"STANDARD","requestedAmount":4000,"termMonths":12}
                """;
    }
}
