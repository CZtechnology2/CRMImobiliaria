package com.crmimobiliario.application.whatsapp;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record TransferConversationRequest(@NotNull UUID userId) {
}
