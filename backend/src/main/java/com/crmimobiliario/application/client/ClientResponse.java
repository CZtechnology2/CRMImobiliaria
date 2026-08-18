package com.crmimobiliario.application.client;

import java.time.Instant;
import java.util.UUID;

public record ClientResponse(
        UUID id,
        String name,
        String email,
        String phone,
        String document,
        UUID favoriteAgentId,
        Instant createdAt
) {
}
