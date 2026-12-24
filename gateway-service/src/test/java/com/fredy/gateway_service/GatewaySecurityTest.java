package com.fredy.gateway_service;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "app.jwt.secret=test-secret-with-at-least-thirty-two-bytes",
                "app.jwt.issuer=auth-service"
        })
class GatewaySecurityTest {

    private static final String SECRET = "test-secret-with-at-least-thirty-two-bytes";
    private static final HttpServer DOWNSTREAM = startDownstream();

    @DynamicPropertySource
    static void downstreamUris(DynamicPropertyRegistry registry) {
        String uri = "http://localhost:" + DOWNSTREAM.getAddress().getPort();
        registry.add("AUTH_SERVICE_URI", () -> uri);
        registry.add("CLIENTS_SERVICE_URI", () -> uri);
    }

    @LocalServerPort
    private int port;

    @Value("${spring.cloud.gateway.server.webflux.httpclient.response-timeout}")
    private Duration responseTimeout;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Test
    void rejectsProtectedRouteWithoutToken() throws Exception {
        assertEquals(401, get("/api/clients", null).statusCode());
    }

    @Test
    void rejectsProtectedRouteWithInvalidToken() throws Exception {
        assertEquals(401, get("/api/clients", "not-a-jwt").statusCode());
    }

    @Test
    void acceptsProtectedRouteWithValidToken() throws Exception {
        assertEquals(200, get("/api/clients", token()).statusCode());
    }

    @Test
    void allowsLoginWithoutToken() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri("/api/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"username\":\"asesor\",\"password\":\"x\"}"))
                .build();

        assertEquals(200, httpClient.send(request, HttpResponse.BodyHandlers.ofString()).statusCode());
    }

    /** Regresión defecto 1: el fallback debe seguir devolviendo un 503 controlado y sin token. */
    @Test
    void fallbackReturnsControlled503WithoutToken() throws Exception {
        HttpResponse<String> response = get("/fallback/credits-service", null);

        assertEquals(503, response.statusCode());
        assertTrue(response.body().contains("Servicio temporalmente no disponible"));
        assertTrue(response.body().contains("credits-service"));
    }

    /** Regresión defecto 1: el presupuesto del gateway debe tolerar la primera escritura en frío. */
    @Test
    void responseTimeoutToleratesSlowColdStartWrites() {
        assertTrue(responseTimeout.compareTo(Duration.ofSeconds(10)) >= 0,
                "response-timeout debe ser >= 10s para el arranque en frío; actual=" + responseTimeout);
    }

    /** Regresión: el circuit breaker cortaba a 1s (valor por defecto) aunque response-timeout fuera 15s. */
    @Test
    void circuitBreakerWaitsForResponsesSlowerThanOneSecond() throws Exception {
        assertEquals(200, get("/api/clients/slow", token()).statusCode());
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path)).GET();
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private String token() {
        SecretKey key = new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        JwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("auth-service")
                .subject("asesor")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(60))
                .claim("role", "ASESOR_COMERCIAL")
                .build();
        return encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    private static HttpServer startDownstream() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/api/clients", exchange -> respond(exchange));
            server.createContext("/api/clients/slow", exchange -> respondSlowly(exchange));
            server.createContext("/api/auth/login", exchange -> respond(exchange));
            server.start();
            return server;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void respond(com.sun.net.httpserver.HttpExchange exchange) throws IOException {
        byte[] body = "[]".getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

    private static void respondSlowly(com.sun.net.httpserver.HttpExchange exchange) throws IOException {
        try {
            Thread.sleep(1500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        respond(exchange);
    }

    @AfterAll
    static void stopDownstream() {
        DOWNSTREAM.stop(0);
    }
}
