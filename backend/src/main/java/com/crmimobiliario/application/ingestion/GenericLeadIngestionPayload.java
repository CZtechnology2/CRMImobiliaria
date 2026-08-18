package com.crmimobiliario.application.ingestion;

import com.crmimobiliario.domain.lead.LeadChannel;
import com.crmimobiliario.domain.lead.LeadSource;

/**
 * Formato normalizado aceito pelo webhook genérico (site, landing pages,
 * middleware de automação apontando para portais como Zap/Viva Real/OLX) e
 * usado internamente como forma intermediária de toda linha de importação
 * CSV/Excel antes de entrar na fila.
 */
public record GenericLeadIngestionPayload(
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
