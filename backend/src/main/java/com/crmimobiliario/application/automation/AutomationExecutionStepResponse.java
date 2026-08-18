package com.crmimobiliario.application.automation;

import com.crmimobiliario.domain.automation.AutomationStepStatus;

import java.time.Instant;
import java.util.UUID;

public record AutomationExecutionStepResponse(
        UUID id, String nodeId, String nodeType, AutomationStepStatus status,
        String input, String output, String error, Instant startedAt, Instant finishedAt) {
}
