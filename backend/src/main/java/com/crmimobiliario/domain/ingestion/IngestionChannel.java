package com.crmimobiliario.domain.ingestion;

/** Por qual porta de entrada o payload chegou — usado só para auditoria/depuração, não confundir com {@code LeadChannel}. */
public enum IngestionChannel {
    GENERIC,
    FACEBOOK_LEAD_ADS,
    GOOGLE_ADS,
    CSV_IMPORT
}
