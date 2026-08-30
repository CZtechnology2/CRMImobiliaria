package com.crmimobiliario.application.ingestion;

import com.crmimobiliario.domain.ingestion.IngestionChannel;
import com.crmimobiliario.domain.ingestion.IngestionStatus;
import com.crmimobiliario.domain.ingestion.LeadIngestionLog;
import com.crmimobiliario.domain.lead.LeadChannel;
import com.crmimobiliario.domain.lead.LeadSource;
import com.crmimobiliario.domain.tenant.Tenant;
import com.crmimobiliario.infrastructure.persistence.LeadIngestionLogJpaRepository;
import com.crmimobiliario.infrastructure.persistence.TenantJpaRepository;
import com.crmimobiliario.infrastructure.security.TenantContext;
import com.crmimobiliario.shared.exception.BusinessException;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import com.crmimobiliario.shared.exception.UnauthorizedException;
import lombok.RequiredArgsConstructor;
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
 */
@Service
@RequiredArgsConstructor
public class LeadIngestionService {

    private final TenantJpaRepository tenantJpaRepository;
    private final LeadIngestionLogJpaRepository ingestionLogJpaRepository;
    private final LeadIngestionPublisher publisher;
    private final ObjectMapper objectMapper;

    @Transactional
    public IngestionAckResponse submitGeneric(String token, GenericLeadIngestionPayload payload) {
        Tenant tenant = resolveTenant(token);
        LeadSource source = payload.source() != null ? payload.source() : LeadSource.SITE;
        return enqueue(tenant, source, IngestionChannel.GENERIC, payload.name(), payload.email(), payload.phone(),
                payload.channel(), payload.city(), payload.state(), payload.interest(), toJson(payload));
    }

    @Transactional
    public IngestionAckResponse submitFacebookLeadAds(String token, FacebookLeadAdsPayload payload) {
        Tenant tenant = resolveTenant(token);
        Map<String, String> fields = flatten(payload.fieldData(), FacebookLeadAdsPayload.FieldDatum::name,
                datum -> datum.values() == null || datum.values().isEmpty() ? null : datum.values().get(0), true);
        return enqueue(tenant, LeadSource.FACEBOOK_ADS, IngestionChannel.FACEBOOK_LEAD_ADS,
                firstNonBlank(fields.get("full_name"), fields.get("name")),
                fields.get("email"), firstNonBlank(fields.get("phone_number"), fields.get("phone")),
                null, fields.get("city"), null, null, toJson(payload));
    }

    @Transactional
    public IngestionAckResponse submitGoogleAds(String token, GoogleAdsLeadPayload payload) {
        Tenant tenant = resolveTenant(token);
        if (payload.googleKey() != null && !payload.googleKey().equals(tenant.getWebhookToken())) {
            throw new UnauthorizedException("Chave de verificação inválida");
        }
        Map<String, String> fields = flatten(payload.userColumnData(), GoogleAdsLeadPayload.UserColumnDatum::columnId,
                GoogleAdsLeadPayload.UserColumnDatum::stringValue, false);
        return enqueue(tenant, LeadSource.GOOGLE_ADS, IngestionChannel.GOOGLE_ADS,
                fields.get("FULL_NAME"), fields.get("EMAIL"), fields.get("PHONE_NUMBER"),
                null, fields.get("CITY"), fields.get("REGION"), null, toJson(payload));
    }

    @Transactional
    public IngestionAckResponse submitImportRow(UUID tenantId, GenericLeadIngestionPayload payload) {
        Tenant tenant = tenantJpaRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant não encontrado"));
        LeadSource source = payload.source() != null ? payload.source() : LeadSource.IMPORT;
        return enqueue(tenant, source, IngestionChannel.CSV_IMPORT, payload.name(), payload.email(), payload.phone(),
                payload.channel(), payload.city(), payload.state(), payload.interest(), toJson(payload));
    }

    private IngestionAckResponse enqueue(Tenant tenant, LeadSource source, IngestionChannel integration,
            String name, String email, String phone, LeadChannel channel, String city, String state, String interest, String rawPayload) {
        // Endpoints de webhook são públicos (sem JWT), então o tenant não vem
        // do JwtAuthenticationFilter — foi resolvido do webhook_token acima.
        // Precisa ir para o TenantContext antes do INSERT em lead_ingestion_logs
        // (RLS). A limpeza por requisição fica com o JwtAuthenticationFilter.
        TenantContext.set(tenant.getId());

        String resolvedEmail = blankToNull(email);
        String resolvedPhone = blankToNull(phone);
        String resolvedName = firstNonBlank(name, resolvedEmail, resolvedPhone);
        if (resolvedName == null) {
            throw new BusinessException("Payload não contém nome, e-mail nem telefone utilizáveis");
        }

        LeadIngestionLog logEntry = new LeadIngestionLog();
        logEntry.setTenantId(tenant.getId());
        logEntry.setSource(source);
        logEntry.setIntegration(integration);
        logEntry.setStatus(IngestionStatus.QUEUED);
        logEntry.setPayload(rawPayload);
        logEntry = ingestionLogJpaRepository.save(logEntry);

        LeadIngestionMessage message = new LeadIngestionMessage(
                logEntry.getId(), tenant.getId(), resolvedName, resolvedEmail, resolvedPhone,
                source, channel, blankToNull(interest), blankToNull(city), blankToNull(state));
        publisher.publish(message);

        return new IngestionAckResponse(logEntry.getId(), IngestionStatus.QUEUED.name());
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
