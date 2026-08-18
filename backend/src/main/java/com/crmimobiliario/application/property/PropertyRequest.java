package com.crmimobiliario.application.property;

import com.crmimobiliario.domain.property.PropertyStatus;
import com.crmimobiliario.domain.property.PropertyType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record PropertyRequest(
        @NotBlank @Size(max = 255) String title,
        String description,
        @NotNull PropertyType type,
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
        @Size(max = 2) String addressState,
        String addressZipCode
) {
}
