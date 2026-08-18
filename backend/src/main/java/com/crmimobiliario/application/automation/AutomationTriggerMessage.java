package com.crmimobiliario.application.automation;

import com.crmimobiliario.domain.automation.AutomationTriggerType;

import java.util.UUID;

/** Payload da fila automation.trigger — só IDs; o processor recarrega a entidade fresca (mesmo padrão de LeadAiInsightMessage). */
public record AutomationTriggerMessage(UUID tenantId, AutomationTriggerType triggerType, UUID entityId) {
}
