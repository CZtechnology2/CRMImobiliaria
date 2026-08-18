package com.crmimobiliario.application.whatsapp;

import com.crmimobiliario.application.lead.EntityRef;
import com.crmimobiliario.domain.whatsapp.MessageSentiment;
import com.crmimobiliario.domain.whatsapp.MessageUrgency;
import com.crmimobiliario.domain.whatsapp.WhatsAppMessageDirection;
import com.crmimobiliario.domain.whatsapp.WhatsAppMessageStatus;

import java.time.Instant;
import java.util.UUID;

public record WhatsAppMessageResponse(
        UUID id,
        WhatsAppMessageDirection direction,
        String content,
        WhatsAppMessageStatus status,
        MessageSentiment sentiment,
        MessageUrgency urgency,
        boolean aiGenerated,
        EntityRef sender,
        Instant createdAt) {
}
