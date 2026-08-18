package com.crmimobiliario.application.ingestion;

import java.util.List;

public record ImportPreviewResponse(List<String> columns, List<List<String>> sampleRows) {
}
