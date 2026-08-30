package com.crmimobiliario.application.conversation;

import com.crmimobiliario.application.meta.MetaOutboundSender;
import com.crmimobiliario.application.whatsapp.WppConnectOutboundSender;
import com.crmimobiliario.domain.conversation.ChannelInstance;
import com.crmimobiliario.domain.conversation.Conversation;
import com.crmimobiliario.domain.conversation.ConversationMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Único bean que de fato implementa {@link ConversationOutboundSender} —
 * escolhe entre {@link WppConnectOutboundSender} e {@link MetaOutboundSender}
 * pelo canal da instância. Todo o resto do sistema (agente de IA, automações,
 * envio manual do corretor) depende só da interface, sem saber que existe
 * mais de um provedor.
 */
@Component
@RequiredArgsConstructor
public class ConversationOutboundDispatcher implements ConversationOutboundSender {

    private final WppConnectOutboundSender wppConnectOutboundSender;
    private final MetaOutboundSender metaOutboundSender;

    @Override
    public ConversationMessage send(ChannelInstance instance, Conversation conversation, String content,
                                     UUID senderUserId, boolean aiGenerated) {
        return switch (instance.getChannel()) {
            case WHATSAPP -> wppConnectOutboundSender.send(instance, conversation, content, senderUserId, aiGenerated);
            case INSTAGRAM, MESSENGER -> metaOutboundSender.send(instance, conversation, content, senderUserId, aiGenerated);
        };
    }
}
