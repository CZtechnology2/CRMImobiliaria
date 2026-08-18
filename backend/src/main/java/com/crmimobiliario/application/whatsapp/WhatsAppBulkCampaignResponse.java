package com.crmimobiliario.application.whatsapp;

import com.crmimobiliario.application.lead.EntityRef;
import com.crmimobiliario.domain.whatsapp.BulkCampaignStatus;

import java.time.Instant;
import java.util.UUID;

public record WhatsAppBulkCampaignResponse(
        UUID id,
        String name,
        EntityRef instance,
        String messageContent,
        BulkCampaignStatus status,
        int totalRecipients,
        int sentCount,
        int failedCount,
        Instant createdAt,
        Instant completedAt) {
}
