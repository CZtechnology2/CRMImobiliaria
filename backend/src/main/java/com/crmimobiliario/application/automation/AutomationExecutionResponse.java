package com.crmimobiliario.application.automation;

import com.crmimobiliario.domain.automation.AutomationExecutionStatus;
import com.crmimobiliario.domain.automation.AutomationTriggerType;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AutomationExecutionResponse(
        UUID id, UUID flowId, AutomationTriggerType triggerType, UUID entityId, AutomationExecutionStatus status,
        String currentNodeId, Instant startedAt, Instant resumeAt, Instant finishedAt, String error,
        List<AutomationExecutionStepResponse> steps) {
}
