package com.crmimobiliario.application.ingestion;

public record ImportResultResponse(int totalRows, int queuedCount, int errorCount) {
}
