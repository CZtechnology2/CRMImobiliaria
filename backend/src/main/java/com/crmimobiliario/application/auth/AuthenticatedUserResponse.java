package com.crmimobiliario.application.auth;

import java.util.List;
import java.util.UUID;

public record AuthenticatedUserResponse(
        UUID id,
        String name,
        String email,
        String role,
        UUID tenantId,
        List<String> permissions,
        String calendarToken
) {
}
