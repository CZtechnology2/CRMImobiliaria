package com.crmimobiliario.security;

import com.crmimobiliario.infrastructure.security.TenantContext;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

/**
 * Resolve o usuário autenticado a partir do Bearer token em cada requisição
 * e define o {@link TenantContext} para o restante do processamento. Tokens
 * ausentes ou inválidos são tratados como requisição anônima — cabe à regra
 * de autorização de cada rota decidir se isso é aceitável.
 */
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider jwtTokenProvider;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        try {
            String token = extractToken(request);
            if (token != null) {
                authenticate(token);
            }
            filterChain.doFilter(request, response);
        } finally {
            TenantContext.clear();
            SecurityContextHolder.clearContext();
        }
    }

    private void authenticate(String token) {
        try {
            Claims claims = jwtTokenProvider.parseClaims(token);
            UUID userId = UUID.fromString(claims.getSubject());
            String tenantIdRaw = claims.get("tenantId", String.class);
            UUID tenantId = (tenantIdRaw == null || tenantIdRaw.isBlank()) ? null : UUID.fromString(tenantIdRaw);
            String role = claims.get("role", String.class);
            String email = claims.get("email", String.class);
            String name = claims.get("name", String.class);

            @SuppressWarnings("unchecked")
            List<String> permissions = claims.get("permissions", List.class);
            List<SimpleGrantedAuthority> authorities = permissions == null
                    ? List.of()
                    : permissions.stream().map(SimpleGrantedAuthority::new).toList();

            AuthenticatedUser principal = new AuthenticatedUser(userId, tenantId, role, email, name);
            Authentication authentication = new UsernamePasswordAuthenticationToken(principal, null, authorities);
            SecurityContextHolder.getContext().setAuthentication(authentication);
            TenantContext.set(tenantId);
        } catch (RuntimeException ex) {
            SecurityContextHolder.clearContext();
        }
    }

    private String extractToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7);
        }
        return null;
    }
}
