package com.crmimobiliario.application.automation;

import com.crmimobiliario.domain.automation.AutomationTriggerType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AutomationFlowRequest(
        @NotBlank String name,
        String description,
        @NotNull AutomationTriggerType triggerType,
        @NotBlank String definition) {
}
