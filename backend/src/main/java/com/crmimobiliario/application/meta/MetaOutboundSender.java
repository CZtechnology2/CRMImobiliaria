package com.crmimobiliario.application.meta;

import com.crmimobiliario.domain.conversation.ChannelInstance;
import com.crmimobiliario.domain.conversation.Conversation;
import com.crmimobiliario.domain.conversation.ConversationMessage;
import com.crmimobiliario.domain.conversation.MessageDirection;
import com.crmimobiliario.domain.conversation.MessageStatus;
import com.crmimobiliario.infrastructure.persistence.ConversationJpaRepository;
import com.crmimobiliario.infrastructure.persistence.ConversationMessageJpaRepository;
import com.crmimobiliario.integrations.meta.MetaGraphApiClient;
import com.crmimobiliario.integrations.meta.MetaSendResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Envio via Meta Graph API (Instagram e Messenger, mesmo endpoint de Send
 * API) — não implementa {@code ConversationOutboundSender} diretamente pelo
 * mesmo motivo do {@code WppConnectOutboundSender}: é o
 * {@code ConversationOutboundDispatcher} quem implementa a interface e
 * escolhe entre esta classe e a do WhatsApp pelo canal da instância.
 */
@Component
@RequiredArgsConstructor
public class MetaOutboundSender {

    private final MetaGraphApiClient metaGraphApiClient;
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
            MetaSendResult result = metaGraphApiClient.sendTextMessage(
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
