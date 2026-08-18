package com.crmimobiliario.application.presence;

import java.util.Set;
import java.util.UUID;

public record PresenceResponse(Set<UUID> onlineUserIds) {
}
