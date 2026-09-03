package com.crmimobiliario.application.task;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TaskRequest(
        @NotBlank String title,
        String description,
        @NotNull Instant dueAt,
        UUID assignedUserId,
        UUID leadId,
        List<String> checklistItems) {
}
