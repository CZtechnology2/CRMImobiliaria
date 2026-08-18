package com.crmimobiliario.application.notification;

import com.crmimobiliario.domain.notification.NotificationType;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(
        UUID id,
        NotificationType type,
        String title,
        String message,
        UUID leadId,
        UUID appointmentId,
        boolean read,
        Instant createdAt) {
}
