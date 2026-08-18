package com.crmimobiliario.application.whatsapp;

import com.crmimobiliario.domain.whatsapp.WhatsAppConversation;
import com.crmimobiliario.domain.whatsapp.WhatsAppInstance;
import com.crmimobiliario.domain.whatsapp.WhatsAppMessage;
import com.crmimobiliario.domain.whatsapp.WhatsAppMessageDirection;
import com.crmimobiliario.domain.whatsapp.WhatsAppMessageStatus;
import com.crmimobiliario.infrastructure.persistence.WhatsAppConversationJpaRepository;
import com.crmimobiliario.infrastructure.persistence.WhatsAppMessageJpaRepository;
import com.crmimobiliario.integrations.whatsapp.WppConnectApiClient;
import com.crmimobiliario.integrations.whatsapp.WppConnectSendResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

/**
 * Envio de mensagem de WhatsApp + registro como {@link WhatsAppMessage}
 * OUTBOUND, o mesmo padrão que existia repetido três vezes (auto-resposta,
 * envio manual do corretor, disparo em massa) antes desta extração. Sempre
 * persiste a mensagem, mesmo em falha (status FAILED) — o chamador decide se
 * quer fazer alguma contabilidade extra (ex.: contador de campanha) a partir
 * do status retornado.
 */
@Component
@RequiredArgsConstructor
public class WhatsAppOutboundMessageSender {

    private final WppConnectApiClient wppConnectApiClient;
    private final WhatsAppMessageJpaRepository messageJpaRepository;
    private final WhatsAppConversationJpaRepository conversationJpaRepository;

    public WhatsAppMessage send(WhatsAppInstance instance, WhatsAppConversation conversation, String content,
                                 UUID senderUserId, boolean aiGenerated) {
        WhatsAppMessage message = new WhatsAppMessage();
        message.setTenantId(instance.getTenantId());
        message.setConversationId(conversation.getId());
        message.setDirection(WhatsAppMessageDirection.OUTBOUND);
        message.setContent(content);
        message.setSenderUserId(senderUserId);
        message.setAiGenerated(aiGenerated);

        try {
            WppConnectSendResult result = wppConnectApiClient.sendTextMessage(
                    instance.getProviderToken(), conversation.getContactPhone(), content);
            message.setStatus(WhatsAppMessageStatus.SENT);
            message.setProviderMessageId(result.providerMessageId());
        } catch (RuntimeException ex) {
            message.setStatus(WhatsAppMessageStatus.FAILED);
        }

        message = messageJpaRepository.save(message);
        conversation.setLastMessageAt(message.getCreatedAt());
        conversationJpaRepository.save(conversation);
        return message;
    }
}
