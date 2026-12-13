package com.fredy.policies_service;

import com.fredy.policies_service.config.InternalServiceAuthFilter;
import com.fredy.policies_service.config.SecurityConfig;
import com.fredy.policies_service.controller.RiskPolicyController;
import com.fredy.policies_service.dto.PolicyRequest;
import com.fredy.policies_service.entity.RiskPolicy;
import com.fredy.policies_service.service.RiskPolicyService;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = RiskPolicyController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-with-at-least-thirty-two-bytes",
        "app.jwt.issuer=auth-service",
        "app.internal.token=test-internal-token-with-at-least-thirty-two-bytes"
})
class PolicyAuthorizationTest {

    private static final String SECRET = "test-secret-with-at-least-thirty-two-bytes";
    private static final String INTERNAL_TOKEN = "test-internal-token-with-at-least-thirty-two-bytes";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RiskPolicyService service;

    @Test
    void rejectsRequestWithoutToken() throws Exception {
        mockMvc.perform(get("/api/policies/current")).andExpect(status().isUnauthorized());
    }

    @Test
    void policyReadersCanReadCurrentPolicyAndAudit() throws Exception {
        when(service.getCurrent()).thenReturn(new RiskPolicy());
        when(service.auditCurrent()).thenReturn(List.of());

        for (String role : List.of("GERENTE_RIESGO", "ANALISTA_RIESGOS", "AUDITOR")) {
            mockMvc.perform(get("/api/policies/current")
                            .with(jwt().authorities(new SimpleGrantedAuthority(role))))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/policies/current/audit")
                            .with(jwt().authorities(new SimpleGrantedAuthority(role))))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void advisorCannotReadPoliciesOrInternalPolicyEndpoints() throws Exception {
        mockMvc.perform(get("/api/policies/current")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ASESOR_COMERCIAL"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/policies/current/audit")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ASESOR_COMERCIAL"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/policies/active")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ASESOR_COMERCIAL"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/policies/approval-rule")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ASESOR_COMERCIAL")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validLookup()))
                .andExpect(status().isForbidden());
    }

    @Test
    void activeRulesAreOnlyForInternalServices() throws Exception {
        when(service.activeRules()).thenReturn(
                new com.fredy.policies_service.dto.ActivePolicyRulesResponse(1L, 1, List.of(), List.of(), List.of()));

        mockMvc.perform(get("/api/policies/active/rules")
                        .header(InternalServiceAuthFilter.HEADER, INTERNAL_TOKEN))
                .andExpect(status().isOk());
        for (String role : List.of("GERENTE_RIESGO", "ANALISTA_RIESGOS", "ASESOR_COMERCIAL")) {
            mockMvc.perform(get("/api/policies/active/rules")
                            .with(jwt().authorities(new SimpleGrantedAuthority(role))))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void policyReadersCanListVariables() throws Exception {
        when(service.variables()).thenReturn(List.of());

        mockMvc.perform(get("/api/policies/variables")
                        .with(jwt().authorities(new SimpleGrantedAuthority("AUDITOR"))))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/policies/variables")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ASESOR_COMERCIAL"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void internalServicesCanUsePolicySnapshotAndApprovalRule() throws Exception {
        when(service.getCurrent()).thenReturn(new RiskPolicy());

        mockMvc.perform(get("/api/policies/active")
                        .header(InternalServiceAuthFilter.HEADER, INTERNAL_TOKEN))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/policies/approval-rule")
                        .header(InternalServiceAuthFilter.HEADER, INTERNAL_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validLookup()))
                .andExpect(status().isOk());
    }

    @Test
    void invalidInternalTokenIsRejected() throws Exception {
        mockMvc.perform(get("/api/policies/active")
                        .header(InternalServiceAuthFilter.HEADER, "wrong-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void onlyRiskManagerCanSaveCurrentPolicy() throws Exception {
        when(service.saveCurrent(any(PolicyRequest.class), any(), any())).thenReturn(new RiskPolicy());

        mockMvc.perform(put("/api/policies/current")
                        .header("Authorization", "Bearer " + token("GERENTE_RIESGO"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validPolicy()))
                .andExpect(status().isOk());

        verify(service).saveCurrent(
                any(PolicyRequest.class), eq("test-user"), eq("GERENTE_RIESGO"));

        mockMvc.perform(put("/api/policies/current")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ANALISTA_RIESGOS")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validPolicy()))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/policies/current")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ASESOR_COMERCIAL")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validPolicy()))
                .andExpect(status().isForbidden());
    }

    @Test
    void removedWorkflowEndpointsAreNotAvailable() throws Exception {
        mockMvc.perform(post("/api/policies/1/activate")
                        .with(jwt().authorities(new SimpleGrantedAuthority("GERENTE_RIESGO"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/policies")
                        .with(jwt().authorities(new SimpleGrantedAuthority("GERENTE_RIESGO"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectsInvalidPolicyPayload() throws Exception {
        mockMvc.perform(put("/api/policies/current")
                        .with(jwt().authorities(new SimpleGrantedAuthority("GERENTE_RIESGO")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"policyName":"Invalida","minScore":101,"maxAmountAutoApprove":1000,"changeReason":"Prueba"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void requiresChangeReason() throws Exception {
        mockMvc.perform(put("/api/policies/current")
                        .with(jwt().authorities(new SimpleGrantedAuthority("GERENTE_RIESGO")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"policyName":"Politica","minScore":60,"maxAmountAutoApprove":5000}
                                """))
                .andExpect(status().isBadRequest());
    }

    private String validPolicy() {
        return """
                {"policyName":"Politica","minScore":60,"maxAmountAutoApprove":5000,
                 "changeReason":"Ajuste de umbrales",
                 "approvalRules":[{"minAmount":0,"requiredRole":"GERENTE_RIESGO","active":true}]}
                """;
    }

    private String validLookup() {
        return """
                {"amount":1500,"officeCode":"CENTRAL","officeRiskLevel":"MEDIUM","clientRiskLevel":"LOW"}
                """;
    }

    private String token(String role) {
        SecretKey key = new SecretKeySpec(
                SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        JwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("auth-service")
                .subject("test-user")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(60))
                .claim("role", role)
                .build();
        return encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }
}
