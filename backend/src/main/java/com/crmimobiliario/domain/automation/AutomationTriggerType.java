package com.crmimobiliario.domain.automation;

/** Gatilhos suportados pela Fase 10 — cada um é publicado explicitamente pelo service que detecta o evento (ver AutomationTriggerPublisher). */
public enum AutomationTriggerType {
    LEAD_CREATED,
    LEAD_UPDATED,
    LEAD_LOST,
    LEAD_WON,
    PIPELINE_STAGE_CHANGED,
    WHATSAPP_MESSAGE_RECEIVED,
    APPOINTMENT_SCHEDULED
}
