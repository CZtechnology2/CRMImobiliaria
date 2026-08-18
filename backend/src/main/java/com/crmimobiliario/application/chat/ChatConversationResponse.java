package com.crmimobiliario.application.chat;

import com.crmimobiliario.application.lead.EntityRef;
import com.crmimobiliario.domain.chat.ChatConversationType;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ChatConversationResponse(
        UUID id,
        ChatConversationType type,
        String name,
        List<EntityRef> participants,
        ChatMessageResponse lastMessage,
        long unreadCount,
        Instant createdAt) {
}
