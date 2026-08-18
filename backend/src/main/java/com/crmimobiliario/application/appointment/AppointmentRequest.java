package com.crmimobiliario.application.appointment;

import com.crmimobiliario.domain.appointment.AppointmentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.UUID;

public record AppointmentRequest(
        @NotNull AppointmentType type,
        @NotBlank String title,
        String description,
        @NotNull Instant startAt,
        Instant endAt,
        String location,
        UUID leadId,
        UUID clientId,
        UUID propertyId,
        UUID responsibleUserId,
        Integer reminderMinutesBefore) {
}
