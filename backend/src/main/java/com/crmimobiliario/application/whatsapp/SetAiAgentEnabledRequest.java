package com.crmimobiliario.application.whatsapp;

import jakarta.validation.constraints.NotNull;

public record SetAiAgentEnabledRequest(@NotNull Boolean enabled) {
}
