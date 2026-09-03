package com.crmimobiliario.application.property;

import com.crmimobiliario.domain.property.PropertyStatus;
import com.crmimobiliario.domain.property.PropertyType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record PropertyRequest(
        @NotBlank @Size(max = 255) String title,
        String description,
        @NotNull PropertyType type,
        PropertyStatus status,
        @DecimalMin(value = "0", message = "Preço não pode ser negativo") BigDecimal price,
        @DecimalMin(value = "0", message = "Condomínio não pode ser negativo") BigDecimal condominiumFee,
        @DecimalMin(value = "0", message = "IPTU não pode ser negativo") BigDecimal iptu,
        @Min(value = 0, message = "Quartos não pode ser negativo") Integer bedrooms,
        @Min(value = 0, message = "Banheiros não pode ser negativo") Integer bathrooms,
        @Min(value = 0, message = "Vagas não pode ser negativo") Integer parkingSpots,
        @DecimalMin(value = "0", message = "Área não pode ser negativa") BigDecimal areaM2,
        String addressStreet,
        String addressNumber,
        String addressNeighborhood,
        String addressCity,
        @Size(max = 2) String addressState,
        String addressZipCode
) {
}
