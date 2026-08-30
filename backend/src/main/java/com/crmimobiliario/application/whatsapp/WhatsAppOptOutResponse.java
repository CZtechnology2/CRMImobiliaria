package com.crmimobiliario.application.whatsapp;

import com.crmimobiliario.domain.whatsapp.OptOutSource;

import java.time.Instant;
import java.util.UUID;

public record WhatsAppOptOutResponse(UUID id, String phone, String reason, OptOutSource source, Instant createdAt) {
}
