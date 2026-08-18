package com.crmimobiliario.realtime;

import java.util.UUID;

/** Payload broadcast em {@code /topic/tenant.{tenantId}.presence} a cada conexão/desconexão. */
public record PresenceEvent(UUID userId, boolean online) {
}
