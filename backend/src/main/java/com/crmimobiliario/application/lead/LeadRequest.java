package com.crmimobiliario.application.lead;

import com.crmimobiliario.domain.lead.LeadChannel;
import com.crmimobiliario.domain.lead.LeadSource;
import com.crmimobiliario.domain.lead.LeadStatus;
import com.crmimobiliario.domain.property.PropertyType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record LeadRequest(
        @NotBlank @Size(max = 255) String name,
        String email,
        String phone,
        @NotNull LeadSource source,
        LeadChannel channel,
        LeadStatus status,
        UUID responsibleUserId,
        UUID clientId,
        UUID propertyId,
        String interest,
        String city,
        @Size(max = 2) String state,
        BigDecimal priceRangeMin,
        BigDecimal priceRangeMax,
        PropertyType propertyTypeInterest,
        Integer bedroomsInterest,
        Integer score,
        String lossReason,
        Instant lastContactAt,
        Instant nextContactAt,
        UUID pipelineStageId
) {
}
