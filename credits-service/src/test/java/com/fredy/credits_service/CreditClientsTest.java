package com.fredy.credits_service;

import com.fredy.credits_service.client.ClientDirectoryClient;
import com.fredy.credits_service.client.ClientInfo;
import com.fredy.credits_service.client.OfficeDirectoryClient;
import com.fredy.credits_service.client.OfficeInfo;
import com.fredy.credits_service.client.PolicyRuleClient;
import com.fredy.credits_service.client.PolicyRuleSnapshot;
import com.fredy.credits_service.client.RiskEvaluationSnapshot;
import com.fredy.credits_service.client.RiskServiceClient;
import com.fredy.credits_service.exception.RemoteServiceException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class CreditClientsTest {

    private static final String INTERNAL_TOKEN = "test-internal-token-with-at-least-thirty-two-bytes";

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
        MDC.clear();
    }

    @Test
    void clientDirectoryPropagatesBearerToken() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        ClientDirectoryClient client = new ClientDirectoryClient(builder, "http://clients");
        authenticate();
        MDC.put("correlationId", "corr-123");

        server.expect(requestTo("http://clients/api/clients/1"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer test-token"))
                .andExpect(header("X-Correlation-Id", "corr-123"))
                .andRespond(withSuccess(
                        "{\"id\":1,\"segment\":\"STANDARD\",\"officeId\":8}", MediaType.APPLICATION_JSON));

        ClientInfo info = client.findById(1L);

        assertEquals(1L, info.id());
        assertEquals("STANDARD", info.segment());
        assertEquals(8L, info.officeId());
        server.verify();
    }

    @Test
    void clientDirectoryMapsNotFound() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        ClientDirectoryClient client = new ClientDirectoryClient(builder, "http://clients");
        authenticate();

        server.expect(requestTo("http://clients/api/clients/99"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        RemoteServiceException exception = assertThrows(
                RemoteServiceException.class, () -> client.findById(99L));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
    }

    @Test
    void riskServiceSendsEvaluationRequest() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        RiskServiceClient client = new RiskServiceClient(builder, "http://risks");
        authenticate();

        server.expect(requestTo("http://risks/api/risks/evaluate"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer test-token"))
                .andExpect(content().json("""
                        {"creditRequestId":10,"clientSegment":"STANDARD","requestedAmount":4000,"termMonths":12}
                        """))
                .andRespond(withSuccess(
                        "{\"id\":5,\"score\":85,\"result\":\"APPROVED\",\"riskLevel\":\"LOW\"}",
                        MediaType.APPLICATION_JSON));

        RiskEvaluationSnapshot evaluation = client.evaluate(
                10L, "STANDARD", new BigDecimal("4000.00"), 12);

        assertEquals(5L, evaluation.id());
        assertEquals(85, evaluation.score());
        assertEquals("APPROVED", evaluation.result());
        assertEquals("LOW", evaluation.riskLevel());
        server.verify();
    }

    @Test
    void officeDirectoryReturnsOfficeSnapshot() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        OfficeDirectoryClient client = new OfficeDirectoryClient(builder, "http://offices");
        authenticate();

        server.expect(requestTo("http://offices/api/offices/8"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        "{\"id\":8,\"code\":\"CENTRAL\",\"riskLevel\":\"MEDIUM\"}",
                        MediaType.APPLICATION_JSON));

        OfficeInfo office = client.findById(8L);

        assertEquals("CENTRAL", office.code());
        assertEquals("MEDIUM", office.riskLevel());
        server.verify();
    }

    @Test
    void policyClientResolvesRule() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        PolicyRuleClient client = new PolicyRuleClient(builder, "http://policies", INTERNAL_TOKEN);
        authenticate();

        server.expect(requestTo("http://policies/api/policies/approval-rule"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Internal-Service-Token", INTERNAL_TOKEN))
                .andExpect(request -> {
                    if (request.getHeaders().getFirst("Authorization") != null) {
                        throw new AssertionError(
                                "PolicyRuleClient must not propagate the user bearer token");
                    }
                })
                .andExpect(content().json("""
                        {"amount":4000,"officeCode":"CENTRAL","officeRiskLevel":"MEDIUM","clientRiskLevel":"LOW"}
                        """))
                .andRespond(withSuccess(
                        """
                        {"policyId":1,"ruleId":2,"requiredRole":"GERENTE_SUCURSAL","officeScoped":true,
                         "amortizationMethod":"GERMAN","annualInterestRate":11.5,
                         "minimumMonthlyIncome":1750905,"maxPaymentToIncomeRatio":30,
                         "maxDebtToIncomeRatio":40,"requireCodebtorBelowMinimumIncome":true}
                        """,
                        MediaType.APPLICATION_JSON));

        PolicyRuleSnapshot rule = client.resolve(
                new BigDecimal("4000.00"), "CENTRAL", "MEDIUM", "LOW");

        assertEquals(2L, rule.ruleId());
        assertEquals("GERENTE_SUCURSAL", rule.requiredRole());
        assertEquals("GERMAN", rule.amortizationMethod().name());
        assertEquals(0, new BigDecimal("11.5").compareTo(rule.annualInterestRate()));
        assertEquals(0, new BigDecimal("1750905").compareTo(rule.minimumMonthlyIncome()));
        assertEquals(0, new BigDecimal("30").compareTo(rule.maxPaymentToIncomeRatio()));
        assertEquals(0, new BigDecimal("40").compareTo(rule.maxDebtToIncomeRatio()));
        assertTrue(rule.requireCodebtorBelowMinimumIncome());
        server.verify();
    }

    @Test
    void policyClientMapsConflictToConflictStatus() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        PolicyRuleClient client = new PolicyRuleClient(builder, "http://policies", INTERNAL_TOKEN);
        authenticate();

        server.expect(requestTo("http://policies/api/policies/approval-rule"))
                .andExpect(header("X-Internal-Service-Token", INTERNAL_TOKEN))
                .andRespond(withStatus(HttpStatus.CONFLICT));

        RemoteServiceException exception = assertThrows(RemoteServiceException.class,
                () -> client.resolve(new BigDecimal("4000.00"), "CENTRAL", "MEDIUM", "LOW"));

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
    }

    private void authenticate() {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "HS256")
                .subject("asesor")
                .claim("role", "ASESOR_COMERCIAL")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60))
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }
}
