package com.crmimobiliario.application.whatsapp;

import jakarta.validation.constraints.NotBlank;

public record RegisterOptOutRequest(@NotBlank String phone, String reason) {
}
