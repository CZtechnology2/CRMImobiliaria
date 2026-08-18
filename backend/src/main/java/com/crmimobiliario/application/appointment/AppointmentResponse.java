package com.crmimobiliario.application.appointment;

import com.crmimobiliario.application.lead.EntityRef;
import com.crmimobiliario.domain.appointment.AppointmentStatus;
import com.crmimobiliario.domain.appointment.AppointmentType;

import java.time.Instant;
import java.util.UUID;

public record AppointmentResponse(
        UUID id,
        AppointmentType type,
        String title,
        String description,
        Instant startAt,
        Instant endAt,
        String location,
        EntityRef lead,
        EntityRef client,
        EntityRef property,
        EntityRef responsible,
        AppointmentStatus status,
        Integer reminderMinutesBefore,
        Instant reminderSentAt,
        String outcome,
        Instant createdAt,
        Instant updatedAt) {
}
