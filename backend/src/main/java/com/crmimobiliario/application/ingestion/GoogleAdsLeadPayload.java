package com.crmimobiliario.application.ingestion;

import java.util.List;

/**
 * Formato do webhook de Lead Form Extensions do Google Ads. {@code googleKey}
 * é o segredo compartilhado configurado na UI do Google Ads — aqui reusamos
 * o próprio webhook_token do tenant como esse segredo. {@code leadId} é o
 * identificador do lead atribuído pelo Google (campo real do payload,
 * usado como external_id de idempotência — ver LeadIngestionService); nulo
 * apenas em integrações antigas/de terceiros que não o repassam, caso em que
 * a idempotência cai no fallback de hash do payload.
 */
public record GoogleAdsLeadPayload(
        String googleKey, String leadId, String campaignId, String formId, List<UserColumnDatum> userColumnData) {

    public record UserColumnDatum(String columnId, String stringValue) {
    }
}
