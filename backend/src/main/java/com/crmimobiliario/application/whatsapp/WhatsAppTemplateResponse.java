package com.crmimobiliario.application.whatsapp;

import java.time.Instant;
import java.util.UUID;

public record WhatsAppTemplateResponse(UUID id, String title, String content, Instant createdAt, Instant updatedAt) {
}
