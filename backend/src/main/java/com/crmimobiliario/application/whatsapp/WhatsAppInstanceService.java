package com.crmimobiliario.application.whatsapp;

import com.crmimobiliario.application.audit.AuditService;
import com.crmimobiliario.domain.audit.AuditAction;
import com.crmimobiliario.domain.conversation.ChannelInstance;
import com.crmimobiliario.domain.conversation.ChannelInstanceStatus;
import com.crmimobiliario.infrastructure.persistence.ChannelInstanceJpaRepository;
import com.crmimobiliario.integrations.whatsapp.WppConnectApiClient;
import com.crmimobiliario.integrations.whatsapp.WppConnectInstanceResult;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.shared.Slugify;
import com.crmimobiliario.shared.TokenGenerator;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Gestão de instâncias (números) de WhatsApp conectados via WPPConnect.
 * Sem RLS na tabela subjacente (ver comentário na migration V8) — o
 * isolamento por tenant aqui é garantido manualmente em cada consulta.
 */
@Service
@RequiredArgsConstructor
public class WhatsAppInstanceService {

    private final ChannelInstanceJpaRepository instanceJpaRepository;
    private final WppConnectApiClient wppConnectApiClient;
    private final AuditService auditService;

    @Value("${app.public-api-url}")
    private String publicApiUrl;

    @Transactional(readOnly = true)
    public List<WhatsAppInstanceResponse> listInstances(AuthenticatedUser actor) {
        return instanceJpaRepository.findAllByTenantId(actor.tenantId()).stream().map(this::toResponse).toList();
    }

    /**
     * De propósito SEM {@code @Transactional}: o WPPConnect começa a chamar
     * nosso webhook (evento de QR, depois status) assim que a sessão inicia,
     * de forma assíncrona, potencialmente em milissegundos — se a criação da
     * instância estivesse na mesma transação da chamada ao WPPConnect, o
     * webhook chegaria antes do commit e {@code findByWebhookToken} não
     * encontraria a linha (404), exatamente a mesma classe de corrida já
     * corrigida nos publishers de RabbitMQ desta fase. Por isso o insert
     * inicial é salvo (e commitado, via a transação implícita do
     * {@code save()}) ANTES de chamar o WPPConnect.
     */
    public WhatsAppInstanceResponse connectInstance(ConnectInstanceRequest request, AuthenticatedUser actor) {
        String pairingPhoneNumber = normalizePhoneNumber(request.pairingPhoneNumber());

        ChannelInstance instance = new ChannelInstance();
        instance.setTenantId(actor.tenantId());
        instance.setName(request.name());
        instance.setProviderInstanceName(generateUniqueProviderName(actor.tenantId(), request.name()));
        instance.setWebhookToken(TokenGenerator.generate());
        instance.setStatus(ChannelInstanceStatus.CONNECTING);
        instance.setPairingPhoneNumber(pairingPhoneNumber);
        instance = instanceJpaRepository.save(instance);

        String webhookUrl = publicApiUrl + "/webhooks/whatsapp/" + instance.getWebhookToken();
        WppConnectInstanceResult result = wppConnectApiClient.createInstance(instance.getProviderInstanceName(), webhookUrl, pairingPhoneNumber);
        instance.setQrCodeBase64(result.qrCodeBase64());
        instance.setPhonePairingCode(result.phoneCode());
        instance.setProviderToken(result.token());
        instance = instanceJpaRepository.save(instance);

        return toResponse(instance);
    }

    @Transactional
    public WhatsAppInstanceResponse refreshQrCode(UUID id, AuthenticatedUser actor) {
        ChannelInstance instance = findOwned(id, actor);
        String webhookUrl = publicApiUrl + "/webhooks/whatsapp/" + instance.getWebhookToken();
        WppConnectInstanceResult result = wppConnectApiClient.refreshQrCode(
                instance.getProviderToken(), webhookUrl, instance.getPairingPhoneNumber());
        instance.setQrCodeBase64(result.qrCodeBase64());
        instance.setPhonePairingCode(result.phoneCode());
        instance.setStatus(ChannelInstanceStatus.CONNECTING);
        instance.setUpdatedAt(Instant.now());
        return toResponse(instanceJpaRepository.save(instance));
    }

    /**
     * O código de pareamento por telefone falha silenciosamente (WhatsApp
     * recusa no celular) se faltar o DDI — erro real observado: usuário
     * digitou só DDD+número (ex.: "21995216834", 11 dígitos) e o WhatsApp
     * tentou parear um número diferente do dele. Já que o produto é
     * exclusivamente para o mercado brasileiro, um número de 10 ou 11
     * dígitos sem "55" na frente é assumido como brasileiro sem DDI e
     * recebe o prefixo automaticamente.
     */
    private String normalizePhoneNumber(String rawPhoneNumber) {
        if (rawPhoneNumber == null || rawPhoneNumber.isBlank()) {
            return null;
        }
        String digitsOnly = rawPhoneNumber.replaceAll("\\D", "");
        if (digitsOnly.isBlank()) {
            return null;
        }
        if ((digitsOnly.length() == 10 || digitsOnly.length() == 11) && !digitsOnly.startsWith("55")) {
            digitsOnly = "55" + digitsOnly;
        }
        return digitsOnly;
    }

    @Transactional
    public WhatsAppInstanceResponse syncStatus(UUID id, AuthenticatedUser actor) {
        ChannelInstance instance = findOwned(id, actor);
        applyState(instance, wppConnectApiClient.getConnectionState(instance.getProviderToken()));
        return toResponse(instanceJpaRepository.save(instance));
    }

    @Transactional
    public WhatsAppInstanceResponse setAiAgentEnabled(UUID id, boolean enabled, AuthenticatedUser actor) {
        ChannelInstance instance = findOwned(id, actor);
        boolean previous = instance.isAiAgentEnabled();
        instance.setAiAgentEnabled(enabled);
        instance.setUpdatedAt(Instant.now());
        WhatsAppInstanceResponse response = toResponse(instanceJpaRepository.save(instance));
        auditService.record(AuditAction.AI_AGENT_TOGGLED, instance.getId(),
                "Agente de IA " + (enabled ? "ligado" : "desligado") + " na instância \"" + instance.getName() + "\"",
                java.util.Map.of("aiAgentEnabled", previous), java.util.Map.of("aiAgentEnabled", enabled));
        return response;
    }

    @Transactional
    public void disconnectInstance(UUID id, AuthenticatedUser actor) {
        ChannelInstance instance = findOwned(id, actor);
        wppConnectApiClient.deleteInstance(instance.getProviderToken());
        instance.setStatus(ChannelInstanceStatus.DISCONNECTED);
        instance.setQrCodeBase64(null);
        instance.setPhonePairingCode(null);
        instance.setUpdatedAt(Instant.now());
        instanceJpaRepository.save(instance);
        auditService.record(AuditAction.INTEGRATION_CONFIGURED, instance.getId(),
                "Instância de WhatsApp \"" + instance.getName() + "\" desconectada", null,
                java.util.Map.of("channel", "WHATSAPP", "status", "DISCONNECTED"));
    }

    private void applyState(ChannelInstance instance, String state) {
        if ("CONNECTED".equals(state)) {
            instance.setStatus(ChannelInstanceStatus.CONNECTED);
            instance.setLastConnectedAt(Instant.now());
            instance.setQrCodeBase64(null);
            instance.setPhonePairingCode(null);
        } else if ("DISCONNECTED".equals(state)) {
            instance.setStatus(ChannelInstanceStatus.DISCONNECTED);
        } else {
            instance.setStatus(ChannelInstanceStatus.CONNECTING);
        }
        instance.setUpdatedAt(Instant.now());
    }

    private ChannelInstance findOwned(UUID id, AuthenticatedUser actor) {
        return instanceJpaRepository.findByIdAndTenantId(id, actor.tenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Instância de WhatsApp não encontrada"));
    }

    private String generateUniqueProviderName(UUID tenantId, String name) {
        String base = "t" + tenantId.toString().substring(0, 8) + "-" + Slugify.of(name);
        String candidate = base;
        int attempt = 0;
        while (instanceJpaRepository.existsByProviderInstanceName(candidate)) {
            attempt++;
            candidate = base + "-" + attempt;
        }
        return candidate;
    }

    private WhatsAppInstanceResponse toResponse(ChannelInstance instance) {
        return new WhatsAppInstanceResponse(
                instance.getId(), instance.getName(), instance.getExternalAccountId(), instance.getStatus(),
                instance.getQrCodeBase64(), instance.getPhonePairingCode(), instance.isAiAgentEnabled(),
                instance.getLastConnectedAt(), instance.getCreatedAt());
    }
}
