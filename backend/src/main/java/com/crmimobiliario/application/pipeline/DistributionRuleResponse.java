package com.crmimobiliario.application.pipeline;

import com.crmimobiliario.application.lead.EntityRef;
import com.crmimobiliario.domain.lead.LeadSource;
import com.crmimobiliario.domain.pipeline.DistributionStrategy;
import com.crmimobiliario.domain.property.PropertyType;

import java.util.List;
import java.util.UUID;

public record DistributionRuleResponse(
        UUID id,
        String name,
        DistributionStrategy strategy,
        int priority,
        boolean active,
        boolean requireCityMatch,
        boolean requireAvailability,
        LeadSource sourceFilter,
        PropertyType propertyTypeFilter,
        List<EntityRef> agents
) {
}
