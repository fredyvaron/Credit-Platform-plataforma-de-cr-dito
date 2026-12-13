package com.fredy.risks_service.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

public class InternalServiceAuthFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Internal-Service-Token";
    public static final String AUTHORITY = "INTERNAL_SERVICE";

    private final byte[] expectedToken;

    public InternalServiceAuthFilter(String token) {
        if (token == null || token.length() < 32) {
            throw new IllegalStateException("INTERNAL_SERVICE_TOKEN must contain at least 32 characters");
        }
        this.expectedToken = token.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        boolean post = HttpMethod.POST.matches(request.getMethod());
        boolean get = HttpMethod.GET.matches(request.getMethod());
        return !((post && ("/api/risks/evaluate".equals(path) || "/api/risks/stage-evaluation".equals(path)))
                || (get && path.matches("/api/risks/credit/\\d+/(evaluation|stage-evaluations)")));
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String provided = request.getHeader(HEADER);
        if (provided != null && MessageDigest.isEqual(
                expectedToken, provided.getBytes(StandardCharsets.UTF_8))) {
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(new UsernamePasswordAuthenticationToken(
                    "internal-service",
                    null,
                    List.of(new SimpleGrantedAuthority(AUTHORITY))));
            SecurityContextHolder.setContext(context);
        }
        filterChain.doFilter(request, response);
    }
}
