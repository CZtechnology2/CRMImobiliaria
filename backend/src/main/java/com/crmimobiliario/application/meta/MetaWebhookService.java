package com.crmimobiliario.application.meta;

import com.crmimobiliario.application.ai.ConversationAgentPublisher;
import com.crmimobiliario.application.ai.ConversationAgentTurnMessage;
import com.crmimobiliario.application.ai.MessageAiAnalysisMessage;
import com.crmimobiliario.application.ai.MessageAiAnalysisPublisher;
import com.crmimobiliario.application.automation.AutomationTriggerMessage;
import com.crmimobiliario.application.automation.AutomationTriggerPublisher;
import com.crmimobiliario.application.notification.NotificationService;
import com.crmimobiliario.domain.automation.AutomationTriggerType;
import com.crmimobiliario.domain.conversation.Channel;
import com.crmimobiliario.domain.conversation.ChannelInstance;
import com.crmimobiliario.domain.conversation.Conversation;
import com.crmimobiliario.domain.conversation.ConversationMessage;
import com.crmimobiliario.domain.conversation.MessageDirection;
import com.crmimobiliario.domain.conversation.MessageStatus;
import com.crmimobiliario.domain.notification.NotificationType;
import com.crmimobiliario.infrastructure.persistence.ChannelInstanceJpaRepository;
import com.crmimobiliario.infrastructure.persistence.ConversationJpaRepository;
import com.crmimobiliario.infrastructure.persistence.ConversationMessageJpaRepository;
import com.crmimobiliario.infrastructure.persistence.LeadJpaRepository;
import com.crmimobiliario.infrastructure.security.TenantContext;
import com.crmimobiliario.realtime.RealtimeEventPublisher;
import com.crmimobiliario.shared.exception.BusinessException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;

/**
 * Processa os eventos que a Meta envia para o webhook único do App (um só
 * endpoint para todas as Pages/contas IG inscritas — diferente do WPPConnect,
 * que tem uma URL por instância). O tenant é resolvido pelo conteúdo do
 * payload: {@code object} diz o canal ("page" = Messenger, "instagram" =
 * Instagram) e o {@code id} de cada {@code entry} é o Page ID ou o IG
 * Business Account ID, usado para achar a linha certa em
 * {@code channel_instances} (ver migration V15). Sem token por instância
 * protegendo essa rota — por isso a assinatura {@code X-Hub-Signature-256}
 * (HMAC-SHA256 com o App Secret) é obrigatória antes de confiar no payload.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MetaWebhookService {

    private final ChannelInstanceJpaRepository instanceJpaRepository;
    private final ConversationJpaRepository conversationJpaRepository;
    private final ConversationMessageJpaRepository messageJpaRepository;
    private final LeadJpaRepository leadJpaRepository;
    private final NotificationService notificationService;
    private final RealtimeEventPublisher realtimeEventPublisher;
    private final MessageAiAnalysisPublisher messageAiAnalysisPublisher;
    private final ConversationAgentPublisher conversationAgentPublisher;
    private final AutomationTriggerPublisher automationTriggerPublisher;
    private final ObjectMapper objectMapper;

    @Value("${app.meta.app-secret}")
    private String appSecret;

    @PersistenceContext
    private EntityManager entityManager;

    @Transactional
    public void handleEvent(String rawBody, String signatureHeader) {
        if (!signatureValid(rawBody, signatureHeader)) {
            throw new BusinessException("Assinatura inválida do webhook da Meta");
        }

        JsonNode payload = objectMapper.readTree(rawBody);
        String object = textOrNull(payload, "object");
        JsonNode entries = payload.get("entry");
        if (entries == null || !entries.isArray()) {
            return;
        }
        for (JsonNode entry : entries) {
            processEntry(object, entry);
        }
    }

    private boolean signatureValid(String rawBody, String signatureHeader) {
        if (appSecret == null || appSecret.isBlank()) {
            log.error("app.meta.app-secret não configurado — recusando webhook da Meta por segurança");
            return false;
        }
        if (signatureHeader == null || !signatureHeader.startsWith("sha256=")) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(appSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] computed = mac.doFinal(rawBody.getBytes(StandardCharsets.UTF_8));
            String computedHex = HexFormat.of().formatHex(computed);
            String expectedHex = signatureHeader.substring("sha256=".length());
            return MessageDigest.isEqual(
                    computedHex.getBytes(StandardCharsets.UTF_8), expectedHex.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            log.error("Falha ao verificar assinatura do webhook da Meta", ex);
            return false;
        }
    }

    private void processEntry(String object, JsonNode entry) {
        String entryId = textOrNull(entry, "id");
        if (entryId == null) {
            return;
        }
        Channel channel = "instagram".equals(object) ? Channel.INSTAGRAM : Channel.MESSENGER;
        ChannelInstance instance = (channel == Channel.INSTAGRAM
                ? instanceJpaRepository.findByMetaIgBusinessAccountId(entryId)
                : instanceJpaRepository.findByMetaPageId(entryId))
                .orElse(null);
        if (instance == null) {
            log.warn("Nenhuma instância conectada para {} {}", channel, entryId);
            return;
        }

        JsonNode messagingEvents = entry.get("messaging");
        if (messagingEvents == null || !messagingEvents.isArray()) {
            return;
        }
        // O array `entry` da Meta pode agrupar várias páginas (tenants) num
        // único POST. handleEvent é @Transactional, então o flush dos INSERTs
        // só ocorreria no commit — sob o tenant do ÚLTIMO entry, violando o
        // WITH CHECK das políticas de RLS dos demais. Flush explícito ao fim
        // de cada entry, enquanto o tenant certo ainda está no contexto,
        // grava as linhas daquele entry sob o tenant correto. Não limpar o
        // contexto aqui (ver WhatsAppWebhookService#handleWebhook): a limpeza
        // por requisição é do JwtAuthenticationFilter.
        TenantContext.set(instance.getTenantId());
        for (JsonNode event : messagingEvents) {
            handleMessagingEvent(instance, event);
        }
        entityManager.flush();
    }

    private void handleMessagingEvent(ChannelInstance instance, JsonNode event) {
        JsonNode message = event.get("message");
        if (message == null || boolOrFalse(message, "is_echo")) {
            return; // eco da nossa própria mensagem enviada pela Send API
        }
        String senderId = textOrNull(event, "sender", "id");
        String text = textOrNull(message, "text");
        if (senderId == null || text == null) {
            return;
        }

        Conversation conversation = conversationJpaRepository.findByInstanceIdAndContactIdentifier(instance.getId(), senderId)
                .orElseGet(() -> createConversation(instance, senderId));
        conversation.setLastMessageAt(Instant.now());
        conversationJpaRepository.save(conversation);

        ConversationMessage savedMessage = new ConversationMessage();
        savedMessage.setTenantId(instance.getTenantId());
        savedMessage.setConversationId(conversation.getId());
        savedMessage.setDirection(MessageDirection.INBOUND);
        savedMessage.setContent(text);
        savedMessage.setStatus(MessageStatus.DELIVERED);
        savedMessage.setProviderMessageId(textOrNull(message, "mid"));
        savedMessage = messageJpaRepository.save(savedMessage);

        messageAiAnalysisPublisher.publish(new MessageAiAnalysisMessage(instance.getTenantId(), savedMessage.getId()));
        automationTriggerPublisher.publish(new AutomationTriggerMessage(
                instance.getTenantId(), AutomationTriggerType.WHATSAPP_MESSAGE_RECEIVED, savedMessage.getId()));

        notifyResponsibleAgent(instance, conversation, senderId, text);
        realtimeEventPublisher.broadcastTenant(instance.getTenantId(), "conversation",
                Map.of("conversationId", conversation.getId().toString()));

        boolean aiAgentActive = instance.isAiAgentEnabled() && conversation.getHandedOffAt() == null;
        if (aiAgentActive) {
            conversationAgentPublisher.publish(new ConversationAgentTurnMessage(instance.getTenantId(), conversation.getId(), savedMessage.getId()));
        }
    }

    private Conversation createConversation(ChannelInstance instance, String senderId) {
        Conversation conversation = new Conversation();
        conversation.setTenantId(instance.getTenantId());
        conversation.setInstanceId(instance.getId());
        conversation.setChannel(instance.getChannel());
        conversation.setContactIdentifier(senderId);
        return conversationJpaRepository.save(conversation);
    }

    private void notifyResponsibleAgent(ChannelInstance instance, Conversation conversation, String senderId, String text) {
        if (conversation.getLeadId() == null) {
            return;
        }
        leadJpaRepository.findById(conversation.getLeadId()).ifPresent(lead -> {
            if (lead.getResponsibleUserId() == null) {
                return;
            }
            String contactLabel = conversation.getContactName() != null ? conversation.getContactName() : senderId;
            notificationService.create(instance.getTenantId(), lead.getResponsibleUserId(), NotificationType.WHATSAPP_MESSAGE_RECEIVED,
                    "Nova mensagem no " + (instance.getChannel() == Channel.INSTAGRAM ? "Instagram" : "Messenger"),
                    contactLabel + ": " + truncate(text, 140), lead.getId(), null);
        });
    }

    private String truncate(String text, int maxLength) {
        return text.length() <= maxLength ? text : text.substring(0, maxLength - 1) + "…";
    }

    private String textOrNull(JsonNode node, String... path) {
        if (node == null) {
            return null;
        }
        JsonNode current = node;
        for (String segment : path) {
            if (current == null || current.isMissingNode() || current.isNull()) {
                return null;
            }
            current = current.get(segment);
        }
        return current != null && !current.isMissingNode() && !current.isNull() ? current.asString() : null;
    }

    private boolean boolOrFalse(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value != null && value.asBoolean(false);
    }
}
