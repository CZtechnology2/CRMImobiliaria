package com.crmimobiliario.application.pipeline;

import com.crmimobiliario.domain.lead.LeadSource;
import com.crmimobiliario.domain.pipeline.DistributionStrategy;
import com.crmimobiliario.domain.property.PropertyType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record DistributionRuleRequest(
        @NotBlank @Size(max = 150) String name,
        @NotNull DistributionStrategy strategy,
        Boolean active,
        Boolean requireCityMatch,
        Boolean requireAvailability,
        LeadSource sourceFilter,
        PropertyType propertyTypeFilter,
        List<UUID> agentIds
) {
}
