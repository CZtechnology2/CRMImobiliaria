package com.crmimobiliario.infrastructure.security;

import java.util.UUID;

/**
 * Tenant do usuário autenticado na requisição atual. Definido pelo filtro de
 * autenticação JWT (ou explicitamente pelo AuthService durante login) e
 * propagado ao Postgres pela {@link TenantAwareDataSource} para alimentar as
 * políticas de Row-Level Security. Nulo = nenhum tenant conhecido ainda
 * (apenas login e cadastro de tenant devem rodar nesse estado).
 */
public final class TenantContext {

    private static final ThreadLocal<UUID> CURRENT = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void set(UUID tenantId) {
        CURRENT.set(tenantId);
    }

    public static UUID get() {
        return CURRENT.get();
    }

    public static void clear() {
        CURRENT.remove();
    }
}
