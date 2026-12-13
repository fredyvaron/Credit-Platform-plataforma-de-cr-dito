package com.fredy.risks_service;

import com.fredy.risks_service.config.SecurityConfig;
import com.fredy.risks_service.controller.StageEvaluationController;
import com.fredy.risks_service.service.StageEvaluationService;
import com.fredy.risks_service.service.policy.RuleEvaluator;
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

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = StageEvaluationController.class)
@Import({SecurityConfig.class, RuleEvaluator.class})
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-with-at-least-thirty-two-bytes",
        "app.jwt.issuer=auth-service",
        "app.internal.token=" + StageEvaluationAuthorizationTest.INTERNAL_TOKEN
})
class StageEvaluationAuthorizationTest {
    static final String INTERNAL_TOKEN = "test-internal-token-with-at-least-thirty-two-bytes";
    private static final String STAGE = """
            {"creditRequestId":10,"stage":"APPROVAL","requestedBy":"gerente","requestedRole":"GERENTE_SUCURSAL",
             "requestedAmount":1000,"termMonths":12,"clientType":"PERSONA_NATURAL"}
            """;
    private static final String RULE_TEST = """
            {"rule":{"code":"R","name":"R","message":"m","action":"BLOCK","stage":"APPROVAL","conditions":[
               {"variableCode":"RATIO","variableLabel":"Razón","dataType":"NUMBER","operator":"GT","threshold":"0.4","groupIndex":0}]},
             "derivedVariables":[{"code":"RATIO","label":"Razón","expression":"OTHER_MONTHLY_OBLIGATIONS / MONTHLY_INCOME"}],
             "facts":{"OTHER_MONTHLY_OBLIGATIONS":"500","MONTHLY_INCOME":"1000"}}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private StageEvaluationService service;

    @Test
    void stageEvaluationIsOnlyForInternalServices() throws Exception {
        mockMvc.perform(post("/api/risks/stage-evaluation")
                        .with(jwt().authorities(new SimpleGrantedAuthority("GERENTE_RIESGO")))
                        .contentType(MediaType.APPLICATION_JSON).content(STAGE))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/risks/credit/10/stage-evaluations")
                        .with(jwt().authorities(new SimpleGrantedAuthority("AUDITOR"))))
                .andExpect(status().isForbidden());

        when(service.history(10L)).thenReturn(List.of());
        mockMvc.perform(get("/api/risks/credit/10/stage-evaluations")
                        .header("X-Internal-Service-Token", INTERNAL_TOKEN))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/risks/stage-evaluation")
                        .header("X-Internal-Service-Token", INTERNAL_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"creditRequestId\":10,\"stage\":\"ANALYSIS\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void riskRolesCanTestRulesWithoutTouchingData() throws Exception {
        for (String role : List.of("GERENTE_RIESGO", "ANALISTA_RIESGOS")) {
            mockMvc.perform(post("/api/risks/rules/test")
                            .with(jwt().authorities(new SimpleGrantedAuthority(role)))
                            .contentType(MediaType.APPLICATION_JSON).content(RULE_TEST))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.fired").value(true))
                    .andExpect(jsonPath("$.facts.RATIO").value("0.5"))
                    .andExpect(jsonPath("$.conditions[0].matched").value(true));
        }
        for (String role : List.of("AUDITOR", "ASESOR_COMERCIAL")) {
            mockMvc.perform(post("/api/risks/rules/test")
                            .with(jwt().authorities(new SimpleGrantedAuthority(role)))
                            .contentType(MediaType.APPLICATION_JSON).content(RULE_TEST))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void invalidTestRuleIsBadRequest() throws Exception {
        mockMvc.perform(post("/api/risks/rules/test")
                        .with(jwt().authorities(new SimpleGrantedAuthority("GERENTE_RIESGO")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"rule":{"code":"R","name":"R","message":"m","action":"BLOCK","conditions":[
                                   {"variableCode":"A","dataType":"NUMBER","operator":"BETWEEN","threshold":"5"}]},
                                 "facts":{"A":"7"}}
                                """))
                .andExpect(status().isBadRequest());
    }
}
