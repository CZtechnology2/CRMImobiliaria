package com.crmimobiliario.security;

/**
 * Contexto de correlação da requisição atual: o {@code X-Request-Id} e a
 * origem (IP, User-Agent). Preenchido pelo {@link RequestIdFilter} em cada
 * requisição HTTP e propagado para os consumidores RabbitMQ via header
 * {@code X-Request-Id} (ver {@code RabbitRequestIdConfig}). Lido pelo
 * {@code AuditService} para carimbar cada linha de {@code audit_log}.
 *
 * ThreadLocal no mesmo espírito do {@link com.crmimobiliario.infrastructure.security.TenantContext}:
 * a limpeza por requisição é responsabilidade de quem preenche (o filtro no
 * caso HTTP; o advice do listener no caso RabbitMQ).
 */
public final class RequestContext {

    private static final ThreadLocal<RequestContext> CURRENT = new ThreadLocal<>();

    private final String requestId;
    private final String ip;
    private final String userAgent;

    private RequestContext(String requestId, String ip, String userAgent) {
        this.requestId = requestId;
        this.ip = ip;
        this.userAgent = userAgent;
    }

    public static void set(String requestId, String ip, String userAgent) {
        CURRENT.set(new RequestContext(requestId, ip, userAgent));
    }

    /** Só o request id — usado nos contextos sem HTTP (listener RabbitMQ, job). */
    public static void set(String requestId) {
        CURRENT.set(new RequestContext(requestId, null, null));
    }

    public static void clear() {
        CURRENT.remove();
    }

    public static String requestId() {
        RequestContext c = CURRENT.get();
        return c == null ? null : c.requestId;
    }

    public static String ip() {
        RequestContext c = CURRENT.get();
        return c == null ? null : c.ip;
    }

    public static String userAgent() {
        RequestContext c = CURRENT.get();
        return c == null ? null : c.userAgent;
    }
}
