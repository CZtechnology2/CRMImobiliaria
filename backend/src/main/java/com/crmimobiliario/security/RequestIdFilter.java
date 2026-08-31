package com.crmimobiliario.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Injeta/propaga o {@code X-Request-Id} de cada requisição: usa o header
 * recebido se for válido, senão gera um. Expõe o valor em três lugares —
 * MDC (para os logs), {@link RequestContext} (para o AuditService e a
 * propagação RabbitMQ) e o header da resposta (para o cliente correlacionar).
 *
 * Registrado ANTES do {@link JwtAuthenticationFilter} em SecurityConfig, para
 * que qualquer log/erro de autenticação já saia correlacionado.
 */
public class RequestIdFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Request-Id";
    public static final String MDC_KEY = "requestId";

    // O header é controlado pelo cliente: limita tamanho e alfabeto, e barra
    // CR/LF (senão vira log injection ao cair no MDC). Fora disso -> gera novo.
    private static final Pattern VALID = Pattern.compile("[A-Za-z0-9._-]{8,64}");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String requestId = sanitize(request.getHeader(HEADER));
        try {
            MDC.put(MDC_KEY, requestId);
            RequestContext.set(requestId, clientIp(request), truncate(request.getHeader("User-Agent"), 400));
            response.setHeader(HEADER, requestId);
            chain.doFilter(request, response);
        } finally {
            RequestContext.clear();
            MDC.remove(MDC_KEY);
        }
    }

    private static String sanitize(String raw) {
        if (raw != null) {
            String trimmed = raw.trim();
            if (VALID.matcher(trimmed).matches()) {
                return trimmed;
            }
        }
        return UUID.randomUUID().toString();
    }

    private static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            // primeiro IP da lista = cliente original (o nginx do docker/ acrescenta o seu no fim)
            return truncate(forwarded.split(",")[0].trim(), 64);
        }
        return truncate(request.getRemoteAddr(), 64);
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
