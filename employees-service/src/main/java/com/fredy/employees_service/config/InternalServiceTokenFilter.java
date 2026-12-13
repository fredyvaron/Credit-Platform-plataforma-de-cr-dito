package com.fredy.employees_service.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Protege los endpoints internos con un token de servicio compartido.
 * No reemplaza la autenticación de usuarios: solo habilita llamadas servicio-a-servicio.
 */
@Component
public class InternalServiceTokenFilter extends OncePerRequestFilter {
    private static final String HEADER = "X-Internal-Service-Token";
    private static final String INTERNAL_PREFIX = "/api/internal/";

    private final byte[] expectedToken;

    public InternalServiceTokenFilter(@Value("${app.internal.token}") String internalToken) {
        if (internalToken == null || internalToken.isBlank()) {
            throw new IllegalStateException("INTERNAL_SERVICE_TOKEN must be set");
        }
        this.expectedToken = internalToken.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        if (request.getRequestURI().startsWith(INTERNAL_PREFIX)) {
            String provided = request.getHeader(HEADER);
            if (provided == null || !MessageDigest.isEqual(
                    provided.getBytes(StandardCharsets.UTF_8), expectedToken)) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType("application/json");
                response.getWriter().write("{\"error\":\"Token de servicio inválido\"}");
                return;
            }
        }
        filterChain.doFilter(request, response);
    }
}
