package com.crmimobiliario.application.ingestion;

import java.util.UUID;

public record IngestionAckResponse(UUID ingestionLogId, String status) {
}
