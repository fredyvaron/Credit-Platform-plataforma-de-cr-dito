package com.fredy.policies_service.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    SecretKey jwtSecretKey(@Value("${app.jwt.secret}") String secret) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET must contain at least 32 bytes");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey secretKey, @Value("${app.jwt.issuer}") String issuer) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(secretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(issuer));
        return decoder;
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("role");
        authorities.setAuthorityPrefix("");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }

    @Bean
    SecurityFilterChain filterChain(
            HttpSecurity http,
            JwtAuthenticationConverter jwtAuthenticationConverter,
            @Value("${app.internal.token}") String internalServiceToken) throws Exception {
        InternalServiceAuthFilter internalServiceAuthFilter =
                new InternalServiceAuthFilter(internalServiceToken);
        http.csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/prometheus", "/error", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/policies/active", "/api/policies/active/rules")
                        .hasAuthority(InternalServiceAuthFilter.AUTHORITY)
                        .requestMatchers(HttpMethod.POST, "/api/policies/approval-rule")
                        .hasAuthority(InternalServiceAuthFilter.AUTHORITY)
                        .requestMatchers(HttpMethod.GET,
                                "/api/policies/current",
                                "/api/policies/current/audit")
                        .hasAnyAuthority("GERENTE_RIESGO", "ANALISTA_RIESGOS", "AUDITOR")
                        .requestMatchers(HttpMethod.PUT, "/api/policies/current")
                        .hasAuthority("GERENTE_RIESGO")
                        .requestMatchers(HttpMethod.GET,
                                "/api/policies/minimum-wages",
                                "/api/policies/minimum-wages/*/audit",
                                "/api/policies/risk-groups",
                                "/api/policies/risk-groups/audit",
                                "/api/policies/variables",
                                "/api/policies/variables/*/audit")
                        .hasAnyAuthority("GERENTE_RIESGO", "ANALISTA_RIESGOS", "AUDITOR")
                        .requestMatchers(HttpMethod.POST, "/api/policies/variables")
                        .hasAuthority("GERENTE_RIESGO")
                        .requestMatchers(HttpMethod.PUT, "/api/policies/variables/*")
                        .hasAuthority("GERENTE_RIESGO")
                        .requestMatchers(HttpMethod.DELETE, "/api/policies/variables/*")
                        .hasAuthority("GERENTE_RIESGO")
                        .requestMatchers(HttpMethod.POST, "/api/policies/minimum-wages")
                        .hasAuthority("GERENTE_RIESGO")
                        .requestMatchers(HttpMethod.PUT,
                                "/api/policies/minimum-wages/*",
                                "/api/policies/risk-groups")
                        .hasAuthority("GERENTE_RIESGO")
                        .requestMatchers("/api/policies/**").denyAll()
                        .anyRequest().authenticated())
                .addFilterBefore(internalServiceAuthFilter, BearerTokenAuthenticationFilter.class)
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)));
        return http.build();
    }
}
