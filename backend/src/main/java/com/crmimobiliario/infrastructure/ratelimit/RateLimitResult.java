package com.crmimobiliario.infrastructure.ratelimit;

/**
 * Resultado de uma tentativa de consumo de cota (ver {@link RateLimiterService}).
 *
 * @param allowed          {@code true} se a requisição pode prosseguir.
 * @param remaining        quanto ainda resta da cota na janela atual (nunca negativo).
 * @param retryAfterSeconds segundos até a janela atual resetar — vira o header {@code Retry-After} quando bloqueado.
 */
public record RateLimitResult(boolean allowed, long remaining, long retryAfterSeconds) {

    public static RateLimitResult allowedUnlimited() {
        return new RateLimitResult(true, Long.MAX_VALUE, 0);
    }
}
