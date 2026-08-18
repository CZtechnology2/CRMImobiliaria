package com.crmimobiliario.application.lead;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record TagRequest(
        @NotBlank @Size(max = 100) String name,
        @Pattern(regexp = "^#[0-9a-fA-F]{6}$", message = "Cor deve estar no formato hexadecimal, ex.: #6b7280") String color
) {
}
