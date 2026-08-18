package com.crmimobiliario.application.lead;

import com.crmimobiliario.domain.lead.LeadActivityType;

import java.time.Instant;
import java.util.UUID;

public record LeadActivityResponse(UUID id, LeadActivityType type, String description, EntityRef actor, Instant createdAt) {
}
