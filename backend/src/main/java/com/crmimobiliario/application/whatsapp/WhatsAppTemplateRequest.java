package com.crmimobiliario.application.whatsapp;

import jakarta.validation.constraints.NotBlank;

public record WhatsAppTemplateRequest(@NotBlank String title, @NotBlank String content) {
}
