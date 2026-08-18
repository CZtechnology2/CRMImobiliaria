package com.crmimobiliario.application.whatsapp;

import jakarta.validation.constraints.NotBlank;

public record ConnectInstanceRequest(@NotBlank String name, String pairingPhoneNumber) {
}
