package com.fredy.auth_service;

import com.fredy.auth_service.entity.AppUser;
import com.fredy.auth_service.repository.AppUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url=jdbc:postgresql://localhost:5432/credit_auth_test",
                "spring.datasource.username=auth_user",
                "spring.datasource.password=auth_pass",
                "spring.liquibase.drop-first=true",
                "app.jwt.secret=test-secret-with-at-least-thirty-two-bytes",
                "app.jwt.issuer=auth-service",
                "app.jwt.ttl=PT10M"
        })
class AuthFlowTest {

    private static final String PASSWORD = "test-password";

    @LocalServerPort
    private int port;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtDecoder jwtDecoder;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
        createUser("risk-manager", "GERENTE_RIESGO", true);
    }

    @Test
    void issuesTokenWithRoleAndIssuer() throws Exception {
        HttpResponse<String> response = login("risk-manager", PASSWORD);

        assertEquals(200, response.statusCode());
        JsonNode body = objectMapper.readTree(response.body());
        assertEquals("GERENTE_RIESGO", body.get("role").asText());
        assertFalse(body.get("token").asText().isBlank());

        Jwt jwt = jwtDecoder.decode(body.get("token").asText());
        assertEquals("risk-manager", jwt.getSubject());
        assertEquals("GERENTE_RIESGO", jwt.getClaimAsString("role"));
        assertEquals("CENTRAL", jwt.getClaimAsString("officeCode"));
        assertEquals("auth-service", jwt.getClaimAsString("iss"));
    }

    @Test
    void rejectsInvalidPassword() throws Exception {
        assertEquals(401, login("risk-manager", "wrong-password").statusCode());
    }

    @Test
    void rejectsDisabledUser() throws Exception {
        createUser("disabled-user", "ASESOR_COMERCIAL", false);

        assertEquals(401, login("disabled-user", PASSWORD).statusCode());
    }

    @Test
    void rejectsMissingCredentials() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(loginUri())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"username\":\"risk-manager\"}"))
                .build();

        assertEquals(400, httpClient.send(request, HttpResponse.BodyHandlers.ofString()).statusCode());
    }

    private HttpResponse<String> login(String username, String password) throws Exception {
        String body = objectMapper.writeValueAsString(new LoginPayload(username, password));
        HttpRequest request = HttpRequest.newBuilder(loginUri())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private URI loginUri() {
        return URI.create("http://localhost:" + port + "/api/auth/login");
    }

    private void createUser(String username, String role, boolean enabled) {
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(PASSWORD));
        user.setRole(role);
        user.setEnabled(enabled);
        user.setOfficeCode("CENTRAL");
        userRepository.save(user);
    }

    private record LoginPayload(String username, String password) {}
}
