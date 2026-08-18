package com.crmimobiliario.application.pipeline;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record MoveLeadStageRequest(@NotNull UUID stageId, Integer position) {
}
