package com.crmimobiliario.application.property;

import com.crmimobiliario.application.attachment.AttachmentResponse;
import com.crmimobiliario.domain.property.PropertyStatus;
import com.crmimobiliario.domain.property.PropertyType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PropertyResponse(
        UUID id,
        String title,
        String description,
        PropertyType type,
        PropertyStatus status,
        BigDecimal price,
        BigDecimal condominiumFee,
        BigDecimal iptu,
        Integer bedrooms,
        Integer bathrooms,
        Integer parkingSpots,
        BigDecimal areaM2,
        String addressStreet,
        String addressNumber,
        String addressNeighborhood,
        String addressCity,
        String addressState,
        String addressZipCode,
        List<AttachmentResponse> media,
        Instant createdAt,
        Instant updatedAt
) {
}
