package com.crmimobiliario.application.pipeline;

import com.crmimobiliario.application.lead.LeadResponse;

import java.util.List;
import java.util.UUID;

public record PipelineBoardResponse(List<Column> columns) {

    public record Column(
            UUID stageId,
            String name,
            int position,
            String color,
            boolean isDefault,
            boolean isWon,
            boolean isLost,
            List<LeadResponse> leads
    ) {
    }
}
