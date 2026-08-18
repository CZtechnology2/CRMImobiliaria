package com.crmimobiliario.application.pipeline;

import java.util.UUID;

public record PipelineStageResponse(
        UUID id,
        String name,
        int position,
        String color,
        boolean isDefault,
        boolean isWon,
        boolean isLost
) {
}
