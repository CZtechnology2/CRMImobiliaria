package com.crmimobiliario.application.ingestion;

import java.time.Instant;
import java.util.UUID;

public record IngestionLogResponse(
        UUID id,
        String source,
        String integration,
        String status,
        String errorMessage,
        UUID leadId,
        Instant createdAt,
        Instant processedAt
) {
}
