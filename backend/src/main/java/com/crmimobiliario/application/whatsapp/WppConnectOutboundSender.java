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
 */
@Component
@RequiredArgsConstructor
public class WppConnectOutboundSender {

    private final WppConnectApiClient wppConnectApiClient;
    private final ConversationMessageJpaRepository messageJpaRepository;
    private final ConversationJpaRepository conversationJpaRepository;

    public ConversationMessage send(ChannelInstance instance, Conversation conversation, String content,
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
}
