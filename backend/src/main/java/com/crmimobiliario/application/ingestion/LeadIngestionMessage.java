package com.crmimobiliario.application.ingestion;

import com.crmimobiliario.domain.lead.LeadChannel;
import com.crmimobiliario.domain.lead.LeadSource;

import java.util.UUID;

/** Payload trafegado na fila RabbitMQ — já normalizado, pronto para virar um Lead. */
public record LeadIngestionMessage(
        UUID ingestionLogId,
        UUID tenantId,
        String name,
        String email,
        String phone,
        LeadSource source,
        LeadChannel channel,
        String interest,
        String city,
        String state
) {
}
