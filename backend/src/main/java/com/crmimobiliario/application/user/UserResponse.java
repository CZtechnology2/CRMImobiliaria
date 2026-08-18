package com.crmimobiliario.application.user;

import com.crmimobiliario.domain.user.Role;
import com.crmimobiliario.domain.user.UserStatus;

import java.time.Instant;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String name,
        String email,
        Role role,
        UserStatus status,
        String city,
        boolean availableForDistribution,
        Instant createdAt
) {
}
