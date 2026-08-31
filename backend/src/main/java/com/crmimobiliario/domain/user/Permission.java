package com.crmimobiliario.domain.user;

/**
 * Catálogo de permissões da plataforma. Novas fases adicionam novas
 * permissões aqui (ex.: LEAD_VIEW, PROPERTY_CREATE) e as atribuem aos papéis
 * relevantes em {@link RolePermissions}.
 */
public enum Permission {
    TENANT_MANAGE,
    USER_VIEW,
    USER_CREATE,
    USER_UPDATE,
    USER_DELETE,

    LEAD_VIEW,
    LEAD_CREATE,
    LEAD_UPDATE,
    LEAD_DELETE,
    LEAD_MERGE,
    LEAD_DISTRIBUTE,

    PIPELINE_MANAGE,
    DASHBOARD_MANAGE,
    INTEGRATIONS_MANAGE,

    PROPERTY_VIEW,
    PROPERTY_CREATE,
    PROPERTY_UPDATE,
    PROPERTY_DELETE,

    CLIENT_VIEW,
    CLIENT_CREATE,
    CLIENT_UPDATE,
    CLIENT_DELETE,

    APPOINTMENT_VIEW,
    APPOINTMENT_CREATE,
    APPOINTMENT_UPDATE,
    APPOINTMENT_DELETE,

    TASK_VIEW,
    TASK_CREATE,
    TASK_UPDATE,
    TASK_DELETE,

    CHAT_VIEW,
    CHAT_SEND,

    WHATSAPP_VIEW,
    WHATSAPP_SEND,
    WHATSAPP_BULK_SEND,
    WHATSAPP_MANAGE,

    AUTOMATION_VIEW,
    AUTOMATION_MANAGE,

    AUDIT_VIEW
}
