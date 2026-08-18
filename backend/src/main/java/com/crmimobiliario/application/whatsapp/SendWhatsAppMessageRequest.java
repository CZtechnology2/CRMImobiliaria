package com.crmimobiliario.application.whatsapp;

import jakarta.validation.constraints.NotBlank;

public record SendWhatsAppMessageRequest(@NotBlank String content) {
}
