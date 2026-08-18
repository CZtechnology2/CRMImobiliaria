package com.crmimobiliario.application.ingestion;

import java.util.List;

/**
 * Formato do webhook de Lead Form Extensions do Google Ads. {@code googleKey}
 * é o segredo compartilhado configurado na UI do Google Ads — aqui reusamos
 * o próprio webhook_token do tenant como esse segredo.
 */
public record GoogleAdsLeadPayload(String googleKey, String campaignId, String formId, List<UserColumnDatum> userColumnData) {

    public record UserColumnDatum(String columnId, String stringValue) {
    }
}
