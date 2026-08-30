package com.crmimobiliario.application.conversation;

import com.crmimobiliario.domain.conversation.ChannelInstance;
import com.crmimobiliario.domain.conversation.Conversation;
import com.crmimobiliario.domain.conversation.ConversationMessage;

import java.util.UUID;

/**
 * Envio de mensagem num canal + registro como {@link ConversationMessage}
 * OUTBOUND. Uma implementação por canal (WPPConnect para WhatsApp, Meta Graph
 * API para Instagram/Messenger) — o restante do sistema (serviço de
 * conversas, agente de IA, automações) depende só desta interface, nunca do
 * provedor concreto.
 */
public interface ConversationOutboundSender {

    ConversationMessage send(ChannelInstance instance, Conversation conversation, String content,
                              UUID senderUserId, boolean aiGenerated);
}
