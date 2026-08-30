package com.crmimobiliario.application.conversation;

import com.crmimobiliario.application.lead.EntityRef;
import com.crmimobiliario.domain.conversation.Channel;

import java.time.Instant;
import java.util.UUID;

public record ConversationResponse(
        UUID id,
        Channel channel,
        EntityRef instance,
        String contactIdentifier,
        String contactName,
        EntityRef lead,
        EntityRef responsible,
        MessageResponse lastMessage,
        Instant lastMessageAt,
        Instant handedOffAt,
        HandlingMode handlingMode,
        Instant createdAt) {
}
