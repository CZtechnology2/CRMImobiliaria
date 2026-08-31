package com.crmimobiliario.domain.audit;

/**
 * Vocabulário canônico das ações auditadas — a ÚNICA lista. O código
 * pontilhado ({@link #code()}) é o que vai para {@code audit_log.action} e o
 * que o filtro da tela de Auditoria consome (servido por
 * {@code GET /api/v1/audit/actions}, derivado deste enum) — assim o filtro
 * nunca diverge do que é emitido.
 *
 * Regras: acrescente no fim, nunca renomeie um código já em uso.
 */
public enum AuditAction {

    LEAD_CREATED("lead.created", "lead"),
    LEAD_UPDATED("lead.updated", "lead"),
    LEAD_DELETED("lead.deleted", "lead"),
    LEAD_STAGE_CHANGED("lead.stage_changed", "lead"),
    LEAD_REASSIGNED("lead.reassigned", "lead"),
    LEAD_MERGED("lead.merged", "lead"),

    USER_CREATED("user.created", "user"),
    USER_UPDATED("user.updated", "user"),
    USER_DELETED("user.deleted", "user"),
    USER_ROLE_CHANGED("user.role_changed", "user"),
    USER_PERMISSIONS_CHANGED("user.permissions_changed", "user"),

    CAMPAIGN_SENT("campaign.sent", "whatsapp_campaign"),

    AI_AGENT_TOGGLED("ai_agent.toggled", "channel_instance"),
    CONVERSATION_HANDED_OFF("conversation.handed_off", "conversation"),

    INTEGRATION_CONFIGURED("integration.configured", "channel_instance"),

    DISTRIBUTION_RULE_CREATED("distribution_rule.created", "distribution_rule"),
    DISTRIBUTION_RULE_UPDATED("distribution_rule.updated", "distribution_rule"),
    DISTRIBUTION_RULE_DELETED("distribution_rule.deleted", "distribution_rule");

    private final String code;
    private final String defaultResourceType;

    AuditAction(String code, String defaultResourceType) {
        this.code = code;
        this.defaultResourceType = defaultResourceType;
    }

    public String code() {
        return code;
    }

    public String defaultResourceType() {
        return defaultResourceType;
    }
}
