package com.crmimobiliario.application.task;

import com.crmimobiliario.application.lead.EntityRef;
import com.crmimobiliario.domain.task.TaskStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TaskResponse(
        UUID id,
        String title,
        String description,
        Instant dueAt,
        TaskStatus status,
        EntityRef assignedTo,
        EntityRef lead,
        Instant completedAt,
        List<ChecklistItemResponse> checklist,
        Instant createdAt,
        Instant updatedAt) {
}
