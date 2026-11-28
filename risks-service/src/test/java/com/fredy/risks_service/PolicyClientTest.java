package com.fredy.risks_service;

import com.fredy.risks_service.client.PolicyClient;
import com.fredy.risks_service.client.PolicySnapshot;
import com.fredy.risks_service.exception.RemoteServiceException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class PolicyClientTest {

    private static final String INTERNAL_TOKEN = "test-internal-token-with-at-least-thirty-two-bytes";

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void fetchesActivePolicyWithInternalServiceToken() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        PolicyClient client = new PolicyClient(builder, "http://policies", INTERNAL_TOKEN);
        MDC.put("correlationId", "corr-456");

        server.expect(requestTo("http://policies/api/policies/active"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("X-Internal-Service-Token", INTERNAL_TOKEN))
                .andExpect(header("X-Correlation-Id", "corr-456"))
                .andExpect(request -> {
                    if (request.getHeaders().getFirst("Authorization") != null) {
                        throw new AssertionError("PolicyClient must not propagate the user bearer token");
                    }
                })
                .andRespond(withSuccess("""
                        {"id":1,"minScore":60,"maxAmountAutoApprove":5000,"lowRiskMinScore":80,"mediumRiskMinScore":60}
                        """, MediaType.APPLICATION_JSON));

        PolicySnapshot policy = client.findActivePolicy();

        assertEquals(1L, policy.id());
        assertEquals(60, policy.minScore());
        assertEquals(0, new BigDecimal("5000").compareTo(policy.maxAmountAutoApprove()));
        assertEquals(80, policy.lowRiskMinScore());
        assertEquals(60, policy.mediumRiskMinScore());
        server.verify();
    }

    @Test
    void mapsMissingPolicyToServiceUnavailable() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        PolicyClient client = new PolicyClient(builder, "http://policies", INTERNAL_TOKEN);

        server.expect(requestTo("http://policies/api/policies/active"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        RemoteServiceException exception = assertThrows(
                RemoteServiceException.class, client::findActivePolicy);

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exception.getStatus());
    }
}
