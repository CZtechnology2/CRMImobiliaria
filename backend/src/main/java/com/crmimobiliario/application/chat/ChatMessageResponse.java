package com.crmimobiliario.application.chat;

import com.crmimobiliario.application.lead.EntityRef;

import java.time.Instant;
import java.util.UUID;

public record ChatMessageResponse(UUID id, UUID conversationId, EntityRef sender, String content, Instant createdAt) {
}
