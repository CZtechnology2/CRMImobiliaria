package com.crmimobiliario.application.ingestion;

import java.util.List;

/**
 * Formato de um lead do Meta Lead Ads já resolvido via Graph API
 * ({@code GET /{leadgen_id}?fields=field_data}). O webhook de assinatura do
 * Meta em si só entrega o {@code leadgen_id}; buscar os dados do campo
 * requer um App do Facebook com permissão de Lead Ads e token de página, o
 * que está fora do escopo desta fase (sem credenciais reais para testar).
 * Na prática, este endpoint é alimentado por uma automação (Zapier/Make) ou
 * por um job futuro que já fez essa resolução.
 */
public record FacebookLeadAdsPayload(String leadgenId, List<FieldDatum> fieldData) {

    public record FieldDatum(String name, List<String> values) {
    }
}
