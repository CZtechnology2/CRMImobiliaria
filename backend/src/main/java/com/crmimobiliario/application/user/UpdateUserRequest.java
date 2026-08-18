package com.crmimobiliario.application.user;

import com.crmimobiliario.domain.user.Role;
import com.crmimobiliario.domain.user.UserStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateUserRequest(
        @NotBlank @Size(max = 255) String name,
        @NotNull Role role,
        @NotNull UserStatus status,
        String city,
        Boolean availableForDistribution
) {
}
