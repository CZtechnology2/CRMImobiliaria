package com.crmimobiliario.application.whatsapp;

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
import com.crmimobiliario.domain.lead.Lead;
import com.crmimobiliario.domain.lead.LeadActivity;
import com.crmimobiliario.domain.lead.LeadActivityType;
import com.crmimobiliario.domain.lead.LeadStatus;
import com.crmimobiliario.domain.notification.NotificationType;
import com.crmimobiliario.domain.whatsapp.AutoReplyTriggerType;
import com.crmimobiliario.domain.whatsapp.OptOutSource;
import com.crmimobiliario.domain.whatsapp.WhatsAppAutoReplyRule;
import com.crmimobiliario.infrastructure.persistence.ChannelInstanceJpaRepository;
import com.crmimobiliario.infrastructure.persistence.ConversationJpaRepository;
import com.crmimobiliario.infrastructure.persistence.ConversationMessageJpaRepository;
import com.crmimobiliario.infrastructure.persistence.LeadActivityJpaRepository;
import com.crmimobiliario.infrastructure.persistence.LeadJpaRepository;
import com.crmimobiliario.infrastructure.persistence.WhatsAppAutoReplyRuleJpaRepository;
import com.crmimobiliario.infrastructure.security.TenantContext;
import com.crmimobiliario.realtime.RealtimeEventPublisher;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Processa os eventos que o WPPConnect envia de volta para o webhook da
 * instância. Chamado pelo {@code WhatsAppWebhookController} — o token da
 * instância já foi resolvido pelo controller (ver comentário na migration V8
 * sobre a ausência de RLS em whatsapp_instances/channel_instances), então
 * aqui já operamos com {@link TenantContext} definido.
 *
 * Diferente da Evolution API, o WPPConnect não envelopa o payload em
 * {@code data} — o evento e a sessão são mesclados no nível raiz junto com os
 * campos originais da mensagem ({@code event}, {@code session}, {@code id},
 * {@code from}, {@code body}, {@code fromMe}, ...), confirmado lendo o código-
 * fonte de {@code callWebHook} no wppconnect-server. Apenas o evento
 * {@code onmessage} é tratado; o WPPConnect não expõe um evento de mudança de
 * status de conexão da própria sessão pelo mesmo webhook genérico — o status
 * é sincronizado via polling (ver {@code WhatsAppInstanceService#syncStatus}
 * e o botão "Verificar conexão" no frontend). O nome exato de alguns campos
 * (sobretudo o de quem enviou a mensagem, "pushname") não pôde ser validado
 * contra uma instância pareada de verdade — revise após o primeiro pareamento
 * real com um celular.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WhatsAppWebhookService {

    private final ChannelInstanceJpaRepository instanceJpaRepository;
    private final ConversationJpaRepository conversationJpaRepository;
    private final ConversationMessageJpaRepository messageJpaRepository;
    private final WhatsAppAutoReplyRuleJpaRepository autoReplyRuleJpaRepository;
    private final LeadJpaRepository leadJpaRepository;
    private final LeadActivityJpaRepository leadActivityJpaRepository;
    private final WppConnectOutboundSender outboundMessageSender;
    private final NotificationService notificationService;
    private final RealtimeEventPublisher realtimeEventPublisher;
    private final MessageAiAnalysisPublisher messageAiAnalysisPublisher;
    private final ConversationAgentPublisher conversationAgentPublisher;
    private final AutomationTriggerPublisher automationTriggerPublisher;
    private final OptOutKeywordDetector optOutKeywordDetector;
    private final WhatsAppOptOutGuard optOutGuard;

    private static final String OPT_OUT_CONFIRMATION_MESSAGE =
            "Você não receberá mais mensagens deste número. Se foi engano, entre em contato para reativar.";

    @Transactional
    public void handleWebhook(String webhookToken, JsonNode payload) {
        ChannelInstance instance = instanceJpaRepository.findByWebhookToken(webhookToken)
                .orElseThrow(() -> new ResourceNotFoundException("Instância de WhatsApp não encontrada"));

        try {
            TenantContext.set(instance.getTenantId());
            String event = textOrNull(payload, "event");
            if ("onmessage".equalsIgnoreCase(event)) {
                handleInboundMessage(instance, payload);
            } else if ("qrcode".equalsIgnoreCase(event)) {
                handleQrCodeRotated(instance, payload);
            } else if ("phoneCode".equalsIgnoreCase(event)) {
                handlePhoneCodeRotated(instance, payload);
            }
            // Outros eventos (ack, presence, reação, etc.) são ignorados por
            // ora — só a mensagem recebida importa para o CRM neste momento.
        } finally {
            TenantContext.clear();
        }
    }

    private void handleInboundMessage(ChannelInstance instance, JsonNode payload) {
        if (boolOrFalse(payload, "fromMe")) {
            return; // eco da nossa própria mensagem enviada; já registrada em sendMessage()
        }

        String from = textOrNull(payload, "from");
        if (from == null) {
            return;
        }
        String phone = from.replaceAll("@.*$", "");
        String pushName = firstNonNull(
                textOrNull(payload, "notifyName"),
                textOrNull(payload, "sender", "pushname"),
                textOrNull(payload, "sender", "formattedName"));
        String messageId = textOrNull(payload, "id");
        String text = textOrNull(payload, "body");
        if (text == null) {
            text = "[mensagem sem suporte a texto]";
        }

        Conversation conversation = conversationJpaRepository.findByInstanceIdAndContactIdentifier(instance.getId(), phone)
                .orElseGet(() -> createConversation(instance, phone, pushName));

        if (conversation.getContactName() == null && pushName != null) {
            conversation.setContactName(pushName);
        }
        conversation.setLastMessageAt(Instant.now());
        conversationJpaRepository.save(conversation);

        ConversationMessage message = new ConversationMessage();
        message.setTenantId(instance.getTenantId());
        message.setConversationId(conversation.getId());
        message.setDirection(MessageDirection.INBOUND);
        message.setContent(text);
        message.setStatus(MessageStatus.DELIVERED);
        message.setProviderMessageId(messageId);
        message = messageJpaRepository.save(message);

        realtimeEventPublisher.broadcastTenant(instance.getTenantId(), "whatsapp",
                Map.of("conversationId", conversation.getId().toString()));

        // Descadastro tem prioridade sobre qualquer outro processamento desta
        // mensagem: nem IA, nem automação, nem auto-resposta devem rodar em
        // cima de um "SAIR" — só a confirmação de opt-out é enviada de volta.
        if (optOutKeywordDetector.matches(text)) {
            handleOptOutRequest(instance, conversation, phone);
            return;
        }

        messageAiAnalysisPublisher.publish(new MessageAiAnalysisMessage(instance.getTenantId(), message.getId()));
        automationTriggerPublisher.publish(new AutomationTriggerMessage(instance.getTenantId(), AutomationTriggerType.WHATSAPP_MESSAGE_RECEIVED, message.getId()));

        notifyResponsibleAgent(instance, conversation, pushName, phone, text);

        boolean aiAgentActive = instance.isAiAgentEnabled() && conversation.getHandedOffAt() == null;
        if (aiAgentActive) {
            conversationAgentPublisher.publish(new ConversationAgentTurnMessage(instance.getTenantId(), conversation.getId(), message.getId()));
        } else {
            evaluateAutoReply(instance, conversation, text);
        }
    }

    private void handleOptOutRequest(ChannelInstance instance, Conversation conversation, String phone) {
        optOutGuard.registerOptOut(instance.getTenantId(), phone, "Pediu para parar de receber mensagens", OptOutSource.INBOUND_KEYWORD);
        log.info("Opt-out registrado via palavra-chave inbound: tenant={}, telefone={}, conversa={}",
                instance.getTenantId(), phone, conversation.getId());
        outboundMessageSender.sendSystemMessage(instance, conversation, OPT_OUT_CONFIRMATION_MESSAGE);
    }

    /**
     * O QR Code e o código de pareamento giram sozinhos a cada 30-60s do lado
     * do WPPConnect/WhatsApp enquanto ninguém escaneia/digita — sem tratar
     * esses eventos, a tela ficava presa mostrando o código da primeira
     * geração, já expirado no momento em que o usuário efetivamente digitava
     * (erro real reproduzido: "código inválido" no celular mesmo com o número
     * correto). O campo "qrcode" aqui vem sem o prefixo de data URI
     * (diferente da resposta HTTP de start-session), por isso a mesma
     * normalização de {@code WppConnectApiClient#asDataUri}.
     */
    private void handleQrCodeRotated(ChannelInstance instance, JsonNode payload) {
        String qrCode = textOrNull(payload, "qrcode");
        if (qrCode == null) {
            return;
        }
        instance.setQrCodeBase64(qrCode.startsWith("data:") ? qrCode : "data:image/png;base64," + qrCode);
        instance.setUpdatedAt(Instant.now());
        instanceJpaRepository.save(instance);
    }

    private void handlePhoneCodeRotated(ChannelInstance instance, JsonNode payload) {
        String phoneCode = textOrNull(payload, "phoneCode");
        if (phoneCode == null) {
            return;
        }
        instance.setPhonePairingCode(phoneCode);
        instance.setUpdatedAt(Instant.now());
        instanceJpaRepository.save(instance);
    }

    private void notifyResponsibleAgent(ChannelInstance instance, Conversation conversation, String pushName, String phone, String text) {
        if (conversation.getLeadId() == null) {
            return;
        }
        leadJpaRepository.findById(conversation.getLeadId()).ifPresent(lead -> {
            if (lead.getResponsibleUserId() == null) {
                return;
            }
            String from = pushName != null ? pushName : phone;
            notificationService.create(instance.getTenantId(), lead.getResponsibleUserId(), NotificationType.WHATSAPP_MESSAGE_RECEIVED,
                    "Nova mensagem no WhatsApp", from + ": " + truncate(text, 140), lead.getId(), null);
        });
    }

    private String truncate(String text, int maxLength) {
        return text.length() <= maxLength ? text : text.substring(0, maxLength - 1) + "…";
    }

    private Conversation createConversation(ChannelInstance instance, String phone, String pushName) {
        Conversation conversation = new Conversation();
        conversation.setTenantId(instance.getTenantId());
        conversation.setInstanceId(instance.getId());
        conversation.setChannel(Channel.WHATSAPP);
        conversation.setContactIdentifier(phone);
        conversation.setContactName(pushName);
        conversation = conversationJpaRepository.save(conversation);

        Conversation finalConversation = conversation;
        leadJpaRepository.findFirstByTenantIdAndPhoneAndStatusNotOrderByCreatedAtDesc(instance.getTenantId(), phone, LeadStatus.MERGED)
                .ifPresent(lead -> linkAndLogAutoMatch(finalConversation, lead));

        return conversation;
    }

    private void linkAndLogAutoMatch(Conversation conversation, Lead lead) {
        conversation.setLeadId(lead.getId());
        conversationJpaRepository.save(conversation);

        LeadActivity activity = new LeadActivity();
        activity.setTenantId(lead.getTenantId());
        activity.setLeadId(lead.getId());
        activity.setType(LeadActivityType.WHATSAPP_CONVERSATION_STARTED);
        activity.setDescription("Conversa de WhatsApp iniciada (" + conversation.getContactIdentifier() + ")");
        leadActivityJpaRepository.save(activity);
    }

    private void evaluateAutoReply(ChannelInstance instance, Conversation conversation, String receivedText) {
        List<WhatsAppAutoReplyRule> rules = new ArrayList<>();
        rules.addAll(autoReplyRuleJpaRepository.findAllByTenantIdAndActiveTrueAndInstanceId(instance.getTenantId(), instance.getId()));
        rules.addAll(autoReplyRuleJpaRepository.findAllByTenantIdAndActiveTrueAndInstanceIdIsNull(instance.getTenantId()));

        String lowerText = receivedText.toLowerCase();
        for (WhatsAppAutoReplyRule rule : rules) {
            boolean matches = rule.getTriggerType() == AutoReplyTriggerType.ANY_MESSAGE
                    || (rule.getKeyword() != null && lowerText.contains(rule.getKeyword().toLowerCase()));
            if (matches) {
                sendAutoReply(instance, conversation, rule.getResponseMessage());
                return;
            }
        }
    }

    private void sendAutoReply(ChannelInstance instance, Conversation conversation, String responseMessage) {
        outboundMessageSender.send(instance, conversation, responseMessage, null, false);
    }

    private String firstNonNull(String... values) {
        for (String value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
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

    private boolean boolOrFalse(JsonNode node, String... path) {
        if (node == null) {
            return false;
        }
        JsonNode current = node;
        for (String segment : path) {
            if (current == null || current.isMissingNode() || current.isNull()) {
                return false;
            }
            current = current.get(segment);
        }
        return current != null && current.asBoolean(false);
    }
}
