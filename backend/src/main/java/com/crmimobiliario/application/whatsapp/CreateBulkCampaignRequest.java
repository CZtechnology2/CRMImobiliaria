package com.crmimobiliario.application.whatsapp;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * {@code appendOptOutFooter}: anexa "Responda SAIR para não receber mais
 * mensagens." ao final do texto resolvido (template ou livre).
 *
 * {@code Boolean} (não {@code boolean}) de propósito — ver o mesmo comentário
 * em {@code SendMessageRequest}: evita quebrar clientes que não mandam este
 * campo no corpo JSON.
 */
public record CreateBulkCampaignRequest(
        @NotNull UUID instanceId,
        @NotBlank String name,
        UUID templateId,
        String messageContent,
        @NotEmpty List<UUID> leadIds,
        Boolean appendOptOutFooter) {
    public CreateBulkCampaignRequest {
        if (appendOptOutFooter == null) {
            appendOptOutFooter = false;
        }
    }
}
