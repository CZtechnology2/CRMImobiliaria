package com.crmimobiliario.application.whatsapp;

import com.crmimobiliario.application.lead.EntityRef;

import java.time.Instant;
import java.util.UUID;

public record WhatsAppConversationResponse(
        UUID id,
        EntityRef instance,
        String contactPhone,
        String contactName,
        EntityRef lead,
        EntityRef responsible,
        WhatsAppMessageResponse lastMessage,
        Instant lastMessageAt,
        Instant handedOffAt,
        WhatsAppHandlingMode handlingMode,
        Instant createdAt) {
}
