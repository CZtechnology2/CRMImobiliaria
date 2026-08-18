package com.crmimobiliario.application.automation;

import com.crmimobiliario.domain.automation.AutomationTriggerType;

import java.time.Instant;
import java.util.UUID;

public record AutomationFlowResponse(
        UUID id, String name, String description, AutomationTriggerType triggerType,
        boolean active, String definition, Instant createdAt, Instant updatedAt) {
}
