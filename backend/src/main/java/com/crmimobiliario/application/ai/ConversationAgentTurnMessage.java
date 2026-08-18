package com.crmimobiliario.application.ai;

import java.util.UUID;

public record ConversationAgentTurnMessage(UUID tenantId, UUID conversationId, UUID inboundMessageId) {
}
