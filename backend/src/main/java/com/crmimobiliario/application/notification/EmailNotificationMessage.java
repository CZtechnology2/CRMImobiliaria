package com.crmimobiliario.application.notification;

import java.util.UUID;

/** Payload da fila de e-mail (Fase 8) — publicado por NotificationService para os NotificationType selecionados. */
public record EmailNotificationMessage(UUID tenantId, UUID userId, String subject, String body) {
}
