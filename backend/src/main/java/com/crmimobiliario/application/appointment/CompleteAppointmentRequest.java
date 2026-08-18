package com.crmimobiliario.application.appointment;

import jakarta.validation.constraints.NotBlank;

public record CompleteAppointmentRequest(@NotBlank String outcome) {
}
