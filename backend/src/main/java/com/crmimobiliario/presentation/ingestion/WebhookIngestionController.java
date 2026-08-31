package com.crmimobiliario.presentation.ingestion;

import com.crmimobiliario.application.ingestion.FacebookLeadAdsPayload;
import com.crmimobiliario.application.ingestion.GenericLeadIngestionPayload;
import com.crmimobiliario.application.ingestion.GoogleAdsLeadPayload;
import com.crmimobiliario.application.ingestion.IngestionAckResponse;
import com.crmimobiliario.application.ingestion.IngestionOutcome;
import com.crmimobiliario.application.ingestion.LeadIngestionService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints públicos (sem JWT) de captura automática de leads. A segurança
 * vem do {@code token} na URL ser um segredo longo e aleatório específico do
 * tenant (ver Tenant.webhookToken) — não há sessão nem cabeçalho de
 * autenticação, já que sistemas externos (Meta, Google, Zapier, formulários
 * de site) não conseguem fazer login. Responde 202 para um evento novo (lead
 * criado de forma assíncrona pela fila, ver LeadIngestionListener) ou 200
 * para um retry já visto antes pela trava de idempotência — nunca erro,
 * mesmo em retry, para não incentivar o chamador a tentar de novo.
 */
@RestController
@RequestMapping("/api/v1/webhooks/ingest")
@RequiredArgsConstructor
@Tag(name = "Webhooks (público)")
public class WebhookIngestionController {

    private final LeadIngestionService leadIngestionService;

    @PostMapping("/{token}")
    public ResponseEntity<IngestionAckResponse> generic(
            @PathVariable String token,
            @RequestBody GenericLeadIngestionPayload payload,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return toResponse(leadIngestionService.submitGeneric(token, payload, idempotencyKey));
    }

    @PostMapping("/{token}/facebook-lead-ads")
    public ResponseEntity<IngestionAckResponse> facebookLeadAds(
            @PathVariable String token, @RequestBody FacebookLeadAdsPayload payload) {
        return toResponse(leadIngestionService.submitFacebookLeadAds(token, payload));
    }

    @PostMapping("/{token}/google-ads")
    public ResponseEntity<IngestionAckResponse> googleAds(
            @PathVariable String token, @RequestBody GoogleAdsLeadPayload payload) {
        return toResponse(leadIngestionService.submitGoogleAds(token, payload));
    }

    private ResponseEntity<IngestionAckResponse> toResponse(IngestionOutcome outcome) {
        HttpStatus status = outcome.duplicate() ? HttpStatus.OK : HttpStatus.ACCEPTED;
        return ResponseEntity.status(status).body(outcome.response());
    }
}
