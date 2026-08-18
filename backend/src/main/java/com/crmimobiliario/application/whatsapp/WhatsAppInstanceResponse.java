package com.crmimobiliario.application.whatsapp;

import com.crmimobiliario.domain.whatsapp.WhatsAppInstanceStatus;

import java.time.Instant;
import java.util.UUID;

public record WhatsAppInstanceResponse(
        UUID id,
        String name,
        String phoneNumber,
        WhatsAppInstanceStatus status,
        String qrCodeBase64,
        String phonePairingCode,
        boolean aiAgentEnabled,
        Instant lastConnectedAt,
        Instant createdAt) {
}
