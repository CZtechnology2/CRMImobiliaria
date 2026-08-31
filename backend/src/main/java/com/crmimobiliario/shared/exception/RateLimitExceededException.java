package com.crmimobiliario.shared.exception;

import lombok.Getter;

/**
 * Lançada por código de aplicação (fora do {@code RateLimitFilter}, que já
 * responde 429 diretamente) quando uma cota de rate limit é excedida — hoje
 * só o teto diário de {@code WHATSAPP_BULK_SEND} (ver
 * {@code WhatsAppBulkCampaignService}). Tratada pelo
 * {@code GlobalExceptionHandler}, que devolve 429 com header
 * {@code Retry-After} e registra a métrica de rejeição pela {@code rule}.
 */
@Getter
public class RateLimitExceededException extends RuntimeException {

    private final long retryAfterSeconds;
    private final String rule;

    public RateLimitExceededException(String message, long retryAfterSeconds, String rule) {
        super(message);
        this.retryAfterSeconds = retryAfterSeconds;
        this.rule = rule;
    }
}
