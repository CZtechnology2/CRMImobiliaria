package com.crmimobiliario.application.pipeline;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PipelineStageRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 7) String color,
        Boolean isDefault,
        Boolean isWon,
        Boolean isLost
) {
}
