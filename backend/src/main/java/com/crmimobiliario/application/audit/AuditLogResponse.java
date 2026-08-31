package com.crmimobiliario.application.audit;

import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.UUID;

/**
 * Uma linha da trilha para a tela de Auditoria. {@code before}/{@code after}/
 * {@code metadata} voltam como JSON já parseado (o front mostra o diff sem
 * re-parsear string).
 */
public record AuditLogResponse(
        UUID id,
        UUID tenantId,
        UUID actorUserId,
        String actorName,
        String actorRole,
        boolean actingAsPlatformAdmin,
        String action,
        String resourceType,
        UUID resourceId,
        String summary,
        JsonNode before,
        JsonNode after,
        JsonNode metadata,
        String requestId,
        String ip,
        String userAgent,
        Instant createdAt) {
}
