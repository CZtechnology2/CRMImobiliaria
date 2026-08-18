package com.crmimobiliario.application.whatsapp;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

public record CreateBulkCampaignRequest(
        @NotNull UUID instanceId,
        @NotBlank String name,
        UUID templateId,
        String messageContent,
        @NotEmpty List<UUID> leadIds) {
}
