package com.crmimobiliario.application.whatsapp;

import com.crmimobiliario.domain.whatsapp.AutoReplyTriggerType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record WhatsAppAutoReplyRuleRequest(
        UUID instanceId,
        @NotNull AutoReplyTriggerType triggerType,
        String keyword,
        @NotBlank String responseMessage,
        boolean active) {
}
