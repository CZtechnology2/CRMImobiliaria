package com.crmimobiliario.domain.user;

/**
 * Perfis de usuário suportados pela plataforma. PLATFORM_ADMIN é o único
 * papel que não pertence a um tenant (opera sobre o cadastro de imobiliárias).
 * Os demais são sempre escopados a um tenant.
 */
public enum Role {
    PLATFORM_ADMIN,
    TENANT_ADMIN,
    MANAGER,
    COORDINATOR,
    AGENT,
    RECEPTIONIST,
    SALES_ASSISTANT
}
