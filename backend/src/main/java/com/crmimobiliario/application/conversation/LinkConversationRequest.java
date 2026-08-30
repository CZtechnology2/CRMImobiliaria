package com.crmimobiliario.application.conversation;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record LinkConversationRequest(@NotNull UUID leadId) {
}
