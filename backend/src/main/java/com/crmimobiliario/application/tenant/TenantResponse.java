package com.crmimobiliario.application.tenant;

import com.crmimobiliario.domain.tenant.TenantStatus;

import java.time.Instant;
import java.util.UUID;

public record TenantResponse(
        UUID id,
        String name,
        String slug,
        String document,
        TenantStatus status,
        Instant createdAt
) {
}
