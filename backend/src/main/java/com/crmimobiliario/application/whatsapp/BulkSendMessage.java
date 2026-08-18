package com.crmimobiliario.application.whatsapp;

import java.util.UUID;

/** Payload enfileirado no RabbitMQ para processar uma campanha de disparo em massa. */
public record BulkSendMessage(UUID tenantId, UUID campaignId) {
}
