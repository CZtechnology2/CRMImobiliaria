package com.crmimobiliario.application.meta;

import com.crmimobiliario.application.audit.AuditService;
import com.crmimobiliario.domain.audit.AuditAction;
import com.crmimobiliario.domain.conversation.Channel;
import com.crmimobiliario.domain.conversation.ChannelInstance;
import com.crmimobiliario.domain.conversation.ChannelInstanceStatus;
import com.crmimobiliario.infrastructure.persistence.ChannelInstanceJpaRepository;
import com.crmimobiliario.integrations.meta.MetaGraphApiClient;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.shared.Slugify;
import com.crmimobiliario.shared.TokenGenerator;
import com.crmimobiliario.shared.exception.BusinessException;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Gestão de instâncias (contas) de Instagram/Messenger conectadas via Meta
 * Graph API. Diferente do WhatsApp/WPPConnect, não há QR Code nem pareamento
 * assíncrono: o Page Access Token já vem pronto (gerado manualmente no Graph
 * API Explorer, ver plano de omnichannel) e a conexão é validada e efetivada
 * de forma síncrona, numa única chamada. Sem RLS na tabela subjacente (mesma
 * {@code channel_instances} do WhatsApp, ver migration V15) — isolamento por
 * tenant garantido manualmente em cada consulta.
 */
@Service
@RequiredArgsConstructor
public class MetaInstanceService {

    private final ChannelInstanceJpaRepository instanceJpaRepository;
    private final MetaGraphApiClient metaGraphApiClient;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public List<MetaInstanceResponse> listInstances(AuthenticatedUser actor) {
        return instanceJpaRepository.findAllByTenantId(actor.tenantId()).stream()
                .filter(instance -> instance.getChannel() != Channel.WHATSAPP)
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public MetaInstanceResponse connectInstance(ConnectMetaInstanceRequest request, AuthenticatedUser actor) {
        if (request.channel() == Channel.WHATSAPP) {
            throw new BusinessException("Use o fluxo de conexão do WhatsApp para o canal WHATSAPP");
        }
        if (request.channel() == Channel.INSTAGRAM && (request.igBusinessAccountId() == null || request.igBusinessAccountId().isBlank())) {
            throw new BusinessException("Informe o ID da conta comercial do Instagram");
        }
        if (request.channel() == Channel.MESSENGER && (request.pageId() == null || request.pageId().isBlank())) {
            throw new BusinessException("Informe o ID da Page do Facebook");
        }

        metaGraphApiClient.verifyAccessToken(request.pageAccessToken());

        ChannelInstance instance = new ChannelInstance();
        instance.setTenantId(actor.tenantId());
        instance.setChannel(request.channel());
        instance.setName(request.name());
        instance.setProviderInstanceName(generateUniqueProviderName(actor.tenantId(), request.name()));
        instance.setProviderToken(request.pageAccessToken());
        instance.setWebhookToken(TokenGenerator.generate());
        instance.setMetaPageId(request.pageId());
        instance.setMetaIgBusinessAccountId(request.igBusinessAccountId());
        instance.setExternalAccountId(request.channel() == Channel.INSTAGRAM ? request.igBusinessAccountId() : request.pageId());
        instance.setStatus(ChannelInstanceStatus.CONNECTED);
        instance.setLastConnectedAt(Instant.now());
        MetaInstanceResponse response = toResponse(instanceJpaRepository.save(instance));
        auditService.record(AuditAction.INTEGRATION_CONFIGURED, instance.getId(),
                "Canal " + instance.getChannel() + " \"" + instance.getName() + "\" conectado", null,
                java.util.Map.of("channel", instance.getChannel().name(), "status", "CONNECTED"));
        return response;
    }

    @Transactional
    public MetaInstanceResponse setAiAgentEnabled(UUID id, boolean enabled, AuthenticatedUser actor) {
        ChannelInstance instance = findOwned(id, actor);
        boolean previous = instance.isAiAgentEnabled();
        instance.setAiAgentEnabled(enabled);
        instance.setUpdatedAt(Instant.now());
        MetaInstanceResponse response = toResponse(instanceJpaRepository.save(instance));
        auditService.record(AuditAction.AI_AGENT_TOGGLED, instance.getId(),
                "Agente de IA " + (enabled ? "ligado" : "desligado") + " no canal \"" + instance.getName() + "\"",
                java.util.Map.of("aiAgentEnabled", previous), java.util.Map.of("aiAgentEnabled", enabled));
        return response;
    }

    @Transactional
    public void disconnectInstance(UUID id, AuthenticatedUser actor) {
        ChannelInstance instance = findOwned(id, actor);
        instance.setStatus(ChannelInstanceStatus.DISCONNECTED);
        instance.setUpdatedAt(Instant.now());
        instanceJpaRepository.save(instance);
        auditService.record(AuditAction.INTEGRATION_CONFIGURED, instance.getId(),
                "Canal " + instance.getChannel() + " \"" + instance.getName() + "\" desconectado", null,
                java.util.Map.of("channel", instance.getChannel().name(), "status", "DISCONNECTED"));
    }

    private ChannelInstance findOwned(UUID id, AuthenticatedUser actor) {
        return instanceJpaRepository.findByIdAndTenantId(id, actor.tenantId())
                .filter(instance -> instance.getChannel() != Channel.WHATSAPP)
                .orElseThrow(() -> new ResourceNotFoundException("Instância da Meta não encontrada"));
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

    private MetaInstanceResponse toResponse(ChannelInstance instance) {
        return new MetaInstanceResponse(
                instance.getId(), instance.getChannel(), instance.getName(), instance.getExternalAccountId(),
                instance.getStatus(), instance.isAiAgentEnabled(), instance.getLastConnectedAt(), instance.getCreatedAt());
    }
}
