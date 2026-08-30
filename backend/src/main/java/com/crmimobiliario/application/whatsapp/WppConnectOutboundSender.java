package com.crmimobiliario.application.whatsapp;

import com.crmimobiliario.domain.conversation.ChannelInstance;
import com.crmimobiliario.domain.conversation.Conversation;
import com.crmimobiliario.domain.conversation.ConversationMessage;
import com.crmimobiliario.domain.conversation.MessageDirection;
import com.crmimobiliario.domain.conversation.MessageStatus;
import com.crmimobiliario.infrastructure.persistence.ConversationJpaRepository;
import com.crmimobiliario.infrastructure.persistence.ConversationMessageJpaRepository;
import com.crmimobiliario.integrations.whatsapp.WppConnectApiClient;
import com.crmimobiliario.integrations.whatsapp.WppConnectSendResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Envio via WPPConnect — a mesma extração que existia repetida três vezes
 * (auto-resposta, envio manual do corretor, disparo em massa) antes desta
 * classe existir. Não implementa {@code ConversationOutboundSender}
 * diretamente: com o adaptador da Meta existindo também, duas implementações
 * do mesmo bean deixariam a injeção por tipo ambígua para quem depende da
 * interface (ver {@code ConversationOutboundDispatcher}, o único bean que de
 * fato implementa a interface e escolhe entre esta classe e a
 * {@code MetaOutboundSender} pelo canal da instância). Sempre persiste a
 * mensagem, mesmo em falha (status FAILED) — o chamador decide se quer fazer
 * alguma contabilidade extra (ex.: contador de campanha) a partir do status
 * retornado.
 *
 * Guarda de opt-out: {@code senderUserId == null} identifica um envio
 * automatizado (agente de IA, auto-resposta, automação — disparo em massa
 * também passa por aqui, mas checa a guarda antes, ver
 * {@code WhatsAppBulkSendProcessor}) — para esses, nenhuma exceção humana é
 * possível, e um número descadastrado bloqueia o envio incondicionalmente.
 * O envio manual do corretor ({@code senderUserId != null}, via
 * {@code ConversationService}) já resolveu a guarda e um eventual override
 * ANTES de chamar este método, então não é checado de novo aqui.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class WppConnectOutboundSender {

    private final WppConnectApiClient wppConnectApiClient;
    private final ConversationMessageJpaRepository messageJpaRepository;
    private final ConversationJpaRepository conversationJpaRepository;
    private final WhatsAppOptOutGuard optOutGuard;

    public ConversationMessage send(ChannelInstance instance, Conversation conversation, String content,
                                     UUID senderUserId, boolean aiGenerated) {
        if (senderUserId == null && optOutGuard.isOptedOut(instance.getTenantId(), conversation.getContactIdentifier())) {
            log.warn("Envio bloqueado: contato {} descadastrado (opt-out), conversa {}",
                    conversation.getContactIdentifier(), conversation.getId());
            return persistBlocked(instance, conversation, content, aiGenerated);
        }
        return doSend(instance, conversation, content, senderUserId, aiGenerated);
    }

    /**
     * Bypassa a guarda de opt-out por completo — uso restrito à confirmação
     * de descadastro em si (ver {@code WhatsAppWebhookService}): o contato
     * acabou de ser registrado como opt-out nesta mesma transação, então o
     * {@link #send} bloquearia até essa última mensagem de confirmação se
     * passasse pelo caminho normal.
     */
    public ConversationMessage sendSystemMessage(ChannelInstance instance, Conversation conversation, String content) {
        return doSend(instance, conversation, content, null, false);
    }

    private ConversationMessage doSend(ChannelInstance instance, Conversation conversation, String content,
                                        UUID senderUserId, boolean aiGenerated) {
        ConversationMessage message = new ConversationMessage();
        message.setTenantId(instance.getTenantId());
        message.setConversationId(conversation.getId());
        message.setDirection(MessageDirection.OUTBOUND);
        message.setContent(content);
        message.setSenderUserId(senderUserId);
        message.setAiGenerated(aiGenerated);

        try {
            WppConnectSendResult result = wppConnectApiClient.sendTextMessage(
                    instance.getProviderToken(), conversation.getContactIdentifier(), content);
            message.setStatus(MessageStatus.SENT);
            message.setProviderMessageId(result.providerMessageId());
        } catch (RuntimeException ex) {
            message.setStatus(MessageStatus.FAILED);
        }

        message = messageJpaRepository.save(message);
        conversation.setLastMessageAt(message.getCreatedAt());
        conversationJpaRepository.save(conversation);
        return message;
    }

    private ConversationMessage persistBlocked(ChannelInstance instance, Conversation conversation, String content, boolean aiGenerated) {
        ConversationMessage message = new ConversationMessage();
        message.setTenantId(instance.getTenantId());
        message.setConversationId(conversation.getId());
        message.setDirection(MessageDirection.OUTBOUND);
        message.setContent(content);
        message.setAiGenerated(aiGenerated);
        message.setStatus(MessageStatus.FAILED);
        return messageJpaRepository.save(message);
    }
}
