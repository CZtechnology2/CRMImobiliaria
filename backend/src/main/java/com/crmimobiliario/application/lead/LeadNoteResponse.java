package com.crmimobiliario.application.lead;

import java.time.Instant;
import java.util.UUID;

public record LeadNoteResponse(UUID id, String content, EntityRef author, Instant createdAt) {
}
