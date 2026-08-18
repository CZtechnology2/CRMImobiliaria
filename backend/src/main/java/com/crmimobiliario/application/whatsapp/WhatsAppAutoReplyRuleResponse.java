package com.crmimobiliario.application.whatsapp;

import com.crmimobiliario.domain.whatsapp.AutoReplyTriggerType;

import java.time.Instant;
import java.util.UUID;

public record WhatsAppAutoReplyRuleResponse(
        UUID id,
        UUID instanceId,
        AutoReplyTriggerType triggerType,
        String keyword,
        String responseMessage,
        boolean active,
        Instant createdAt,
        Instant updatedAt) {
}
