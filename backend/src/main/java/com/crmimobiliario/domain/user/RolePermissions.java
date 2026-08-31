package com.crmimobiliario.domain.user;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Regra de negócio pura que define quais permissões cada papel possui.
 * Centralizado aqui (em vez de tabelas de banco) porque, nesta fase, os
 * papéis são fixos e definidos pela plataforma — não editáveis por tenant.
 */
public final class RolePermissions {

    private static final Map<Role, Set<Permission>> BY_ROLE = new EnumMap<>(Role.class);

    static {
        BY_ROLE.put(Role.PLATFORM_ADMIN, EnumSet.of(Permission.TENANT_MANAGE));

        BY_ROLE.put(Role.TENANT_ADMIN, EnumSet.of(
                Permission.USER_VIEW, Permission.USER_CREATE, Permission.USER_UPDATE, Permission.USER_DELETE,
                Permission.LEAD_VIEW, Permission.LEAD_CREATE, Permission.LEAD_UPDATE, Permission.LEAD_DELETE, Permission.LEAD_MERGE,
                Permission.LEAD_DISTRIBUTE, Permission.PIPELINE_MANAGE, Permission.DASHBOARD_MANAGE, Permission.INTEGRATIONS_MANAGE,
                Permission.PROPERTY_VIEW, Permission.PROPERTY_CREATE, Permission.PROPERTY_UPDATE, Permission.PROPERTY_DELETE,
                Permission.CLIENT_VIEW, Permission.CLIENT_CREATE, Permission.CLIENT_UPDATE, Permission.CLIENT_DELETE,
                Permission.APPOINTMENT_VIEW, Permission.APPOINTMENT_CREATE, Permission.APPOINTMENT_UPDATE, Permission.APPOINTMENT_DELETE,
                Permission.TASK_VIEW, Permission.TASK_CREATE, Permission.TASK_UPDATE, Permission.TASK_DELETE,
                Permission.CHAT_VIEW, Permission.CHAT_SEND,
                Permission.WHATSAPP_VIEW, Permission.WHATSAPP_SEND, Permission.WHATSAPP_BULK_SEND, Permission.WHATSAPP_MANAGE,
                Permission.AUTOMATION_VIEW, Permission.AUTOMATION_MANAGE,
                Permission.AUDIT_VIEW));

        BY_ROLE.put(Role.MANAGER, EnumSet.of(
                Permission.USER_VIEW, Permission.USER_CREATE,
                Permission.LEAD_VIEW, Permission.LEAD_CREATE, Permission.LEAD_UPDATE, Permission.LEAD_DELETE, Permission.LEAD_MERGE,
                Permission.LEAD_DISTRIBUTE, Permission.PIPELINE_MANAGE, Permission.DASHBOARD_MANAGE, Permission.INTEGRATIONS_MANAGE,
                Permission.PROPERTY_VIEW, Permission.PROPERTY_CREATE, Permission.PROPERTY_UPDATE, Permission.PROPERTY_DELETE,
                Permission.CLIENT_VIEW, Permission.CLIENT_CREATE, Permission.CLIENT_UPDATE, Permission.CLIENT_DELETE,
                Permission.APPOINTMENT_VIEW, Permission.APPOINTMENT_CREATE, Permission.APPOINTMENT_UPDATE, Permission.APPOINTMENT_DELETE,
                Permission.TASK_VIEW, Permission.TASK_CREATE, Permission.TASK_UPDATE, Permission.TASK_DELETE,
                Permission.CHAT_VIEW, Permission.CHAT_SEND,
                Permission.WHATSAPP_VIEW, Permission.WHATSAPP_SEND, Permission.WHATSAPP_BULK_SEND, Permission.WHATSAPP_MANAGE,
                Permission.AUTOMATION_VIEW, Permission.AUTOMATION_MANAGE));

        BY_ROLE.put(Role.COORDINATOR, EnumSet.of(
                Permission.USER_VIEW,
                Permission.LEAD_VIEW, Permission.LEAD_CREATE, Permission.LEAD_UPDATE, Permission.LEAD_MERGE,
                Permission.LEAD_DISTRIBUTE, Permission.PIPELINE_MANAGE,
                Permission.PROPERTY_VIEW, Permission.PROPERTY_CREATE, Permission.PROPERTY_UPDATE,
                Permission.CLIENT_VIEW, Permission.CLIENT_CREATE, Permission.CLIENT_UPDATE,
                Permission.APPOINTMENT_VIEW, Permission.APPOINTMENT_CREATE, Permission.APPOINTMENT_UPDATE,
                Permission.TASK_VIEW, Permission.TASK_CREATE, Permission.TASK_UPDATE,
                Permission.CHAT_VIEW, Permission.CHAT_SEND,
                Permission.WHATSAPP_VIEW, Permission.WHATSAPP_SEND, Permission.WHATSAPP_BULK_SEND));

        BY_ROLE.put(Role.AGENT, EnumSet.of(
                Permission.LEAD_VIEW, Permission.LEAD_CREATE, Permission.LEAD_UPDATE,
                Permission.PROPERTY_VIEW,
                Permission.CLIENT_VIEW, Permission.CLIENT_CREATE, Permission.CLIENT_UPDATE,
                Permission.APPOINTMENT_VIEW, Permission.APPOINTMENT_CREATE, Permission.APPOINTMENT_UPDATE,
                Permission.TASK_VIEW, Permission.TASK_CREATE, Permission.TASK_UPDATE,
                Permission.CHAT_VIEW, Permission.CHAT_SEND,
                Permission.WHATSAPP_VIEW, Permission.WHATSAPP_SEND));

        BY_ROLE.put(Role.RECEPTIONIST, EnumSet.of(
                Permission.LEAD_VIEW, Permission.LEAD_CREATE,
                Permission.CLIENT_VIEW, Permission.CLIENT_CREATE,
                Permission.APPOINTMENT_VIEW, Permission.APPOINTMENT_CREATE,
                Permission.TASK_VIEW, Permission.TASK_CREATE,
                Permission.CHAT_VIEW, Permission.CHAT_SEND,
                Permission.WHATSAPP_VIEW, Permission.WHATSAPP_SEND));

        BY_ROLE.put(Role.SALES_ASSISTANT, EnumSet.of(
                Permission.LEAD_VIEW, Permission.LEAD_CREATE, Permission.LEAD_UPDATE,
                Permission.PROPERTY_VIEW,
                Permission.CLIENT_VIEW, Permission.CLIENT_CREATE,
                Permission.APPOINTMENT_VIEW, Permission.APPOINTMENT_CREATE, Permission.APPOINTMENT_UPDATE,
                Permission.TASK_VIEW, Permission.TASK_CREATE, Permission.TASK_UPDATE,
                Permission.CHAT_VIEW, Permission.CHAT_SEND,
                Permission.WHATSAPP_VIEW, Permission.WHATSAPP_SEND));
    }

    private RolePermissions() {
    }

    public static Set<Permission> of(Role role) {
        return BY_ROLE.getOrDefault(role, Set.of());
    }
}
