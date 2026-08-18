package com.crmimobiliario.application.lead;

import com.crmimobiliario.domain.lead.LeadChannel;
import com.crmimobiliario.domain.lead.LeadSource;
import com.crmimobiliario.domain.lead.LeadStatus;
import com.crmimobiliario.domain.property.PropertyType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record LeadResponse(
        UUID id,
        String name,
        String email,
        String phone,
        LeadSource source,
        LeadChannel channel,
        LeadStatus status,
        EntityRef responsible,
        EntityRef client,
        EntityRef property,
        String interest,
        String city,
        String state,
        BigDecimal priceRangeMin,
        BigDecimal priceRangeMax,
        PropertyType propertyTypeInterest,
        Integer bedroomsInterest,
        Integer score,
        Integer aiSellChancePercent,
        String aiScoreReasoning,
        EntityRef aiSuggestedAgent,
        String aiSuggestedAgentReasoning,
        Instant aiAnalyzedAt,
        String lossReason,
        UUID mergedIntoId,
        Instant lastContactAt,
        Instant nextContactAt,
        UUID pipelineStageId,
        Integer stagePosition,
        Instant distributedAt,
        List<TagResponse> tags,
        Instant createdAt,
        Instant updatedAt
) {
}
