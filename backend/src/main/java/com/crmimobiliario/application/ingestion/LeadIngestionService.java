package com.crmimobiliario.application.ingestion;

import com.crmimobiliario.domain.ingestion.IngestionChannel;
import com.crmimobiliario.domain.ingestion.IngestionStatus;
import com.crmimobiliario.domain.ingestion.LeadIngestionLog;
import com.crmimobiliario.domain.lead.LeadChannel;
import com.crmimobiliario.domain.lead.LeadSource;
import com.crmimobiliario.domain.tenant.Tenant;
import com.crmimobiliario.infrastructure.persistence.LeadIngestionLogJpaRepository;
import com.crmimobiliario.infrastructure.persistence.TenantJpaRepository;
import com.crmimobiliario.shared.TokenHasher;
import com.crmimobiliario.shared.exception.BusinessException;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import com.crmimobiliario.shared.exception.UnauthorizedException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Ponto de entrada síncrono da ingestão: resolve o tenant a partir do
 * webhook_token, normaliza o payload de cada origem suportada, grava o log
 * de auditoria (QUEUED) e publica na fila — tudo antes de responder ao
 * chamador, que nunca espera pela criação de fato do lead.
 * <p>
 * Antes de publicar, {@link #enqueue} reserva um external_id de idempotência
 * (ver {@link IngestionIdempotencyService}) — é isso que bloqueia um retry do
 * mesmo evento (mesmo instante ou não) de virar um segundo
 * {@link LeadIngestionLog}/lead, sem depender da deduplicação por conteúdo
 * (telefone/e-mail) que já existe em {@code LeadIngestionProcessor}, essa sim
 * assíncrona e por normalização de valor, não por identidade do evento.
 */
@Service
@RequiredArgsConstructor
public class LeadIngestionService {

    private final TenantJpaRepository tenantJpaRepository;
    private final LeadIngestionLogJpaRepository ingestionLogJpaRepository;
    private final LeadIngestionPublisher publisher;
    private final IngestionIdempotencyService idempotencyService;
    private final ObjectMapper objectMapper;

    @Transactional
    public IngestionOutcome submitGeneric(String token, GenericLeadIngestionPayload payload, String idempotencyKey) {
        Tenant tenant = resolveTenant(token);
        LeadSource source = payload.source() != null ? payload.source() : LeadSource.SITE;
        String externalId = blankToNull(idempotencyKey);
        return enqueue(tenant, source, IngestionChannel.GENERIC, externalId, payload.name(), payload.email(),
                payload.phone(), payload.channel(), payload.city(), payload.state(), payload.interest(), toJson(payload));
    }

    @Transactional
    public IngestionOutcome submitFacebookLeadAds(String token, FacebookLeadAdsPayload payload) {
        Tenant tenant = resolveTenant(token);
        Map<String, String> fields = flatten(payload.fieldData(), FacebookLeadAdsPayload.FieldDatum::name,
                datum -> datum.values() == null || datum.values().isEmpty() ? null : datum.values().get(0), true);
        // leadgenId é o id do lead atribuído pelo próprio Facebook — usado como
        // external_id sempre que presente, em vez de cair no fallback de hash.
        return enqueue(tenant, LeadSource.FACEBOOK_ADS, IngestionChannel.FACEBOOK_LEAD_ADS, blankToNull(payload.leadgenId()),
                firstNonBlank(fields.get("full_name"), fields.get("name")),
                fields.get("email"), firstNonBlank(fields.get("phone_number"), fields.get("phone")),
                null, fields.get("city"), null, null, toJson(payload));
    }

    @Transactional
    public IngestionOutcome submitGoogleAds(String token, GoogleAdsLeadPayload payload) {
        Tenant tenant = resolveTenant(token);
        if (payload.googleKey() != null && !payload.googleKey().equals(tenant.getWebhookToken())) {
            throw new UnauthorizedException("Chave de verificação inválida");
        }
        Map<String, String> fields = flatten(payload.userColumnData(), GoogleAdsLeadPayload.UserColumnDatum::columnId,
                GoogleAdsLeadPayload.UserColumnDatum::stringValue, false);
        return enqueue(tenant, LeadSource.GOOGLE_ADS, IngestionChannel.GOOGLE_ADS, blankToNull(payload.leadId()),
                fields.get("FULL_NAME"), fields.get("EMAIL"), fields.get("PHONE_NUMBER"),
                null, fields.get("CITY"), fields.get("REGION"), null, toJson(payload));
    }

    @Transactional
    public IngestionOutcome submitImportRow(UUID tenantId, GenericLeadIngestionPayload payload, String rowExternalId) {
        Tenant tenant = tenantJpaRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant não encontrado"));
        LeadSource source = payload.source() != null ? payload.source() : LeadSource.IMPORT;
        return enqueue(tenant, source, IngestionChannel.CSV_IMPORT, rowExternalId, payload.name(), payload.email(),
                payload.phone(), payload.channel(), payload.city(), payload.state(), payload.interest(), toJson(payload));
    }

    private IngestionOutcome enqueue(Tenant tenant, LeadSource source, IngestionChannel integration, String externalId,
            String name, String email, String phone, LeadChannel channel, String city, String state, String interest, String rawPayload) {
        String resolvedEmail = blankToNull(email);
        String resolvedPhone = blankToNull(phone);
        String resolvedName = firstNonBlank(name, resolvedEmail, resolvedPhone);
        if (resolvedName == null) {
            throw new BusinessException("Payload não contém nome, e-mail nem telefone utilizáveis");
        }

        // Sem external_id natural do provedor (nem header Idempotency-Key, no
        // caso do genérico): hash do payload normalizado, único fallback
        // disponível — dois eventos com conteúdo idêntico colidem de propósito,
        // é exatamente o retry que essa trava existe para pegar.
        String resolvedExternalId = externalId != null ? externalId : TokenHasher.sha256Hex(rawPayload);

        boolean firstTime;
        try {
            idempotencyService.claim(tenant.getId(), integration, resolvedExternalId);
            firstTime = true;
        } catch (DataIntegrityViolationException ex) {
            firstTime = false;
        }

        if (!firstTime) {
            return duplicateOutcome(tenant.getId(), integration, resolvedExternalId);
        }

        LeadIngestionLog logEntry = new LeadIngestionLog();
        logEntry.setTenantId(tenant.getId());
        logEntry.setSource(source);
        logEntry.setIntegration(integration);
        logEntry.setStatus(IngestionStatus.QUEUED);
        logEntry.setPayload(rawPayload);
        logEntry = ingestionLogJpaRepository.save(logEntry);
        idempotencyService.attachLog(tenant.getId(), integration, resolvedExternalId, logEntry.getId());

        LeadIngestionMessage message = new LeadIngestionMessage(
                logEntry.getId(), tenant.getId(), resolvedName, resolvedEmail, resolvedPhone,
                source, channel, blankToNull(interest), blankToNull(city), blankToNull(state));
        publisher.publish(message);

        return new IngestionOutcome(new IngestionAckResponse(logEntry.getId(), IngestionStatus.QUEUED.name()), false);
    }

    private IngestionOutcome duplicateOutcome(UUID tenantId, IngestionChannel integration, String externalId) {
        UUID existingLogId = idempotencyService.findExistingLogId(tenantId, integration, externalId).orElse(null);
        if (existingLogId == null) {
            // Janela de corrida extremamente estreita: a reserva já existe, mas
            // ainda não foi associada a um log (outra requisição está no meio
            // do enqueue). Não há o que devolver ainda além de "já visto".
            return new IngestionOutcome(new IngestionAckResponse(null, IngestionStatus.DUPLICATE.name()), true);
        }
        String status = ingestionLogJpaRepository.findById(existingLogId)
                .map(log -> log.getStatus().name())
                .orElse(IngestionStatus.DUPLICATE.name());
        return new IngestionOutcome(new IngestionAckResponse(existingLogId, status), true);
    }

    private Tenant resolveTenant(String token) {
        return tenantJpaRepository.findByWebhookToken(token)
                .orElseThrow(() -> new ResourceNotFoundException("Endpoint de webhook não encontrado"));
    }

    private <T> Map<String, String> flatten(List<T> items, java.util.function.Function<T, String> keyFn,
            java.util.function.Function<T, String> valueFn, boolean lowerCaseKey) {
        Map<String, String> map = new HashMap<>();
        if (items == null) {
            return map;
        }
        for (T item : items) {
            String key = keyFn.apply(item);
            String value = valueFn.apply(item);
            if (key != null && value != null) {
                map.put(lowerCaseKey ? key.toLowerCase(Locale.ROOT) : key, value);
            }
        }
        return map;
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    private String toJson(Object payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (RuntimeException ex) {
            return "{}";
        }
    }
}
