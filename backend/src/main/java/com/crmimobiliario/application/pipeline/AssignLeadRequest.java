package com.crmimobiliario.application.pipeline;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AssignLeadRequest(@NotNull UUID userId) {
}
