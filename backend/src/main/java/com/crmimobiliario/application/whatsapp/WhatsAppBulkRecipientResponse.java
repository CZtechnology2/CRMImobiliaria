package com.crmimobiliario.application.whatsapp;

import com.crmimobiliario.application.lead.EntityRef;
import com.crmimobiliario.domain.whatsapp.RecipientStatus;

import java.time.Instant;
import java.util.UUID;

public record WhatsAppBulkRecipientResponse(UUID id, EntityRef lead, String phone, RecipientStatus status, String errorMessage, Instant sentAt) {
}
