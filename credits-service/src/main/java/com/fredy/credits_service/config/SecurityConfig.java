package com.fredy.credits_service.config;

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
import org.springframework.security.web.SecurityFilterChain;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String[] APPROVER_ROLES = {
            "GERENTE_SUCURSAL",
            "ANALISTA_RIESGOS",
            "GERENTE_RIESGO"
    };

    /** Roles de negocio que pueden consultar solicitudes. ADMINISTRADOR_RRHH queda fuera a propósito. */
    private static final String[] CREDIT_READER_ROLES = {
            "CAJERO",
            "ASESOR_COMERCIAL",
            "ANALISTA_CREDITO",
            "ANALISTA_RIESGOS",
            "SUBGERENTE_SUCURSAL",
            "GERENTE_SUCURSAL",
            "DIRECTOR_SUCURSAL",
            "GERENTE_RIESGO",
            "AUDITOR",
            "OFICIAL_CUMPLIMIENTO"
    };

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
            JwtAuthenticationConverter jwtAuthenticationConverter) throws Exception {
        http.csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/prometheus", "/error", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/credits").hasAuthority("ASESOR_COMERCIAL")
                        .requestMatchers(HttpMethod.POST, "/api/credits/*/approve").hasAnyAuthority(APPROVER_ROLES)
                        .requestMatchers(HttpMethod.POST, "/api/credits/*/retry-risk")
                        .hasAnyAuthority("ASESOR_COMERCIAL", "GERENTE_SUCURSAL",
                                "ANALISTA_RIESGOS", "GERENTE_RIESGO")
                        .requestMatchers(HttpMethod.POST, "/api/credits/*/resubmit-risk")
                        .hasAuthority("ASESOR_COMERCIAL")
                        .requestMatchers(HttpMethod.POST, "/api/credits/*/co-debtor")
                        .hasAnyAuthority("ASESOR_COMERCIAL", "ANALISTA_CREDITO")
                        .requestMatchers(HttpMethod.POST, "/api/credits/*/compliance-review")
                        .hasAuthority("OFICIAL_CUMPLIMIENTO")
                        .requestMatchers(HttpMethod.POST, "/api/credits/*/reject")
                        .hasAnyAuthority("ANALISTA_RIESGOS", "GERENTE_RIESGO", "ANALISTA_CREDITO",
                                "SUBGERENTE_SUCURSAL", "GERENTE_SUCURSAL",
                                "DIRECTOR_SUCURSAL")
                        .requestMatchers(HttpMethod.POST, "/api/credits/*/disburse")
                        .hasAnyAuthority("CAJERO", "ANALISTA_CREDITO", "SUBGERENTE_SUCURSAL",
                                "GERENTE_SUCURSAL", "DIRECTOR_SUCURSAL")
                        .anyRequest().hasAnyAuthority(CREDIT_READER_ROLES))
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)));
        return http.build();
    }
}
