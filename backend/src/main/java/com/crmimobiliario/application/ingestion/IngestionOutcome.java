package com.crmimobiliario.application.ingestion;

/**
 * {@code duplicate} distingue um evento novo (fila acabou de ser
 * publicada, resposta deve ser 202) de um retry já visto antes pela trava de
 * idempotência (nada novo foi publicado, resposta deve ser 200) — ver
 * WebhookIngestionController e LeadIngestionService#enqueue.
 */
public record IngestionOutcome(IngestionAckResponse response, boolean duplicate) {
}
