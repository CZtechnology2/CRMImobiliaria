package com.crmimobiliario.application.conversation;

import com.crmimobiliario.application.lead.EntityRef;
import com.crmimobiliario.domain.conversation.MessageDirection;
import com.crmimobiliario.domain.conversation.MessageSentiment;
import com.crmimobiliario.domain.conversation.MessageStatus;
import com.crmimobiliario.domain.conversation.MessageUrgency;

import java.time.Instant;
import java.util.UUID;

public record MessageResponse(
        UUID id,
        MessageDirection direction,
        String content,
        MessageStatus status,
        MessageSentiment sentiment,
        MessageUrgency urgency,
        boolean aiGenerated,
        EntityRef sender,
        Instant createdAt) {
}
