package com.crmimobiliario.security;

import com.crmimobiliario.infrastructure.ratelimit.RateLimitMetrics;
import com.crmimobiliario.infrastructure.ratelimit.RateLimitResult;
import com.crmimobiliario.infrastructure.ratelimit.RateLimiterService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.time.Duration;
import java.util.Locale;

/**
 * Freio de brute-force/flood nas rotas mais expostas — roda antes de
 * {@link JwtAuthenticationFilter} (ver {@code SecurityConfig}), então cobre
 * também as rotas públicas (login, cadastro de tenant, webhooks) que nunca
 * chegam a autenticar. O teto diário de WHATSAPP_BULK_SEND fica fora deste
 * filtro de propósito: precisa do tenant já autenticado, então é checado
 * direto em {@code WhatsAppBulkCampaignService} usando o mesmo
 * {@link RateLimiterService}.
 *
 * Cada regra é independente e configurável em application.yml
 * (`app.rate-limit.*`) sem precisar recompilar — só reiniciar o processo.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RateLimitFilter extends OncePerRequestFilter {

    private static final String LOGIN_PATH = "/api/v1/auth/login";
    private static final String REGISTER_TENANT_PATH = "/api/v1/auth/register-tenant";
    private static final String META_WEBHOOK_PATH = "/api/v1/webhooks/meta";
    private static final String[] TOKENED_WEBHOOK_PREFIXES = {
            "/api/v1/webhooks/ingest/",
            "/api/v1/webhooks/whatsapp/",
    };

    private final RateLimiterService rateLimiterService;
    private final RateLimitMetrics metrics;
    private final JsonErrorResponseWriter responseWriter;
    private final ObjectMapper objectMapper;

    @Value("${app.rate-limit.enabled:true}")
    private boolean enabled;
    @Value("${app.rate-limit.login.ip-limit:5}")
    private int loginIpLimit;
    @Value("${app.rate-limit.login.ip-window-seconds:60}")
    private long loginIpWindowSeconds;
    @Value("${app.rate-limit.login.email-limit:10}")
    private int loginEmailLimit;
    @Value("${app.rate-limit.login.email-window-seconds:60}")
    private long loginEmailWindowSeconds;
    @Value("${app.rate-limit.register-tenant.ip-limit:3}")
    private int registerTenantIpLimit;
    @Value("${app.rate-limit.register-tenant.ip-window-seconds:60}")
    private long registerTenantIpWindowSeconds;
    @Value("${app.rate-limit.webhooks.limit:120}")
    private int webhookLimit;
    @Value("${app.rate-limit.webhooks.window-seconds:60}")
    private long webhookWindowSeconds;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (!enabled) {
            filterChain.doFilter(request, response);
            return;
        }

        String method = request.getMethod();
        String path = request.getRequestURI();

        if ("POST".equals(method) && LOGIN_PATH.equals(path)) {
            handleLogin(request, response, filterChain);
            return;
        }
        if ("POST".equals(method) && REGISTER_TENANT_PATH.equals(path)) {
            if (reject(request, response, "register-tenant", "register-tenant-ip:" + clientIp(request),
                    registerTenantIpLimit, Duration.ofSeconds(registerTenantIpWindowSeconds))) {
                return;
            }
            filterChain.doFilter(request, response);
            return;
        }
        String webhookToken = extractWebhookToken(path);
        if ("POST".equals(method) && webhookToken != null) {
            if (reject(request, response, "webhook", "webhook-token:" + webhookToken,
                    webhookLimit, Duration.ofSeconds(webhookWindowSeconds))) {
                return;
            }
            filterChain.doFilter(request, response);
            return;
        }
        if ("POST".equals(method) && META_WEBHOOK_PATH.equals(path)) {
            // Sem token por instância no path — a Meta registra um único
            // webhook por App para todos os Pages/contas IG inscritos (ver
            // MetaWebhookService). O IP de origem é sempre da infraestrutura
            // da Meta, então isto não distingue tenants entre si, mas ainda
            // limita o dano de um payload malformado gerando flood.
            if (reject(request, response, "webhook-meta", "webhook-meta-ip:" + clientIp(request),
                    webhookLimit, Duration.ofSeconds(webhookWindowSeconds))) {
                return;
            }
            filterChain.doFilter(request, response);
            return;
        }

        filterChain.doFilter(request, response);
    }

    private void handleLogin(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws IOException, ServletException {
        if (reject(request, response, "login-ip", "login-ip:" + clientIp(request),
                loginIpLimit, Duration.ofSeconds(loginIpWindowSeconds))) {
            return;
        }

        CachedBodyHttpServletRequest wrapped = new CachedBodyHttpServletRequest(request);
        String email = extractEmail(wrapped.getCachedBody());
        if (email != null && !email.isBlank()) {
            String key = "login-email:" + email.toLowerCase(Locale.ROOT);
            if (reject(wrapped, response, "login-email", key, loginEmailLimit, Duration.ofSeconds(loginEmailWindowSeconds))) {
                return;
            }
        }
        filterChain.doFilter(wrapped, response);
    }

    private String extractEmail(byte[] body) {
        if (body.length == 0) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(body);
            JsonNode emailNode = node.get("email");
            return emailNode != null && !emailNode.isMissingNode() && !emailNode.isNull() ? emailNode.asString() : null;
        } catch (Exception ex) {
            // Corpo malformado — deixa a validação normal do controller (Bean
            // Validation em LoginRequest) reportar isso; aqui só não dá pra
            // aplicar a cota por e-mail.
            return null;
        }
    }

    private boolean reject(HttpServletRequest request, HttpServletResponse response, String rule, String key,
                            int limit, Duration window) throws IOException {
        RateLimitResult result = rateLimiterService.tryConsume(key, limit, window);
        if (!result.allowed()) {
            metrics.recordRejection(rule);
            response.setHeader("Retry-After", String.valueOf(result.retryAfterSeconds()));
            responseWriter.write(request, response, HttpStatus.TOO_MANY_REQUESTS,
                    "Muitas tentativas. Tente novamente em instantes.");
            log.warn("Rate limit excedido: regra={}, chave={}", rule, key);
            return true;
        }
        return false;
    }

    private String extractWebhookToken(String path) {
        for (String prefix : TOKENED_WEBHOOK_PREFIXES) {
            if (path.startsWith(prefix)) {
                String rest = path.substring(prefix.length());
                int slash = rest.indexOf('/');
                String token = slash >= 0 ? rest.substring(0, slash) : rest;
                return token.isBlank() ? null : token;
            }
        }
        return null;
    }

    /**
     * Confia no {@code X-Forwarded-For} setado pelo nginx/Cloudflare Tunnel
     * na frente do backend (ver docker-compose.prod.yml) — sem proxy
     * reverso configurado corretamente para sobrescrever esse header (nunca
     * repassar o valor recebido do cliente), ele seria falsificável; aceitável
     * aqui porque o único proxy reverso desta topologia é o nosso próprio
     * nginx.
     */
    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
