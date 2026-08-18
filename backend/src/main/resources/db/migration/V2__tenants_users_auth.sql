-- Tenants: raiz de escopo multi-tenant. Não tem tenant_id (não é protegida
-- por RLS), gerenciada apenas por PLATFORM_ADMIN e pelo fluxo de onboarding.
CREATE TABLE tenants (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name        varchar(255) NOT NULL,
    slug        varchar(100) NOT NULL UNIQUE,
    document    varchar(32),
    status      varchar(20) NOT NULL DEFAULT 'ACTIVE',
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now()
);

-- Users: escopados por tenant_id, exceto PLATFORM_ADMIN (tenant_id nulo).
-- email é único globalmente porque o login não sabe a priori a qual tenant
-- o usuário pertence.
CREATE TABLE users (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       uuid REFERENCES tenants (id),
    name            varchar(255) NOT NULL,
    email           varchar(255) NOT NULL UNIQUE,
    password_hash   varchar(255) NOT NULL,
    role            varchar(30) NOT NULL,
    status          varchar(20) NOT NULL DEFAULT 'ACTIVE',
    created_at      timestamptz NOT NULL DEFAULT now(),
    updated_at      timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_platform_admin_no_tenant CHECK (
        (role = 'PLATFORM_ADMIN' AND tenant_id IS NULL)
        OR (role <> 'PLATFORM_ADMIN' AND tenant_id IS NOT NULL)
    )
);

CREATE INDEX idx_users_tenant_id ON users (tenant_id);

-- Refresh tokens: tenant_id é desnormalizado a partir do usuário para que a
-- política de RLS abaixo não precise de um JOIN com `users`.
CREATE TABLE refresh_tokens (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     uuid NOT NULL REFERENCES users (id),
    tenant_id   uuid,
    token_hash  varchar(64) NOT NULL UNIQUE,
    expires_at  timestamptz NOT NULL,
    revoked_at  timestamptz,
    created_at  timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX idx_refresh_tokens_user_id ON refresh_tokens (user_id);
CREATE INDEX idx_refresh_tokens_token_hash ON refresh_tokens (token_hash);

-- Row-Level Security: trava de segurança no próprio banco contra vazamento
-- entre tenants, independente de qualquer filtro (ou falta dele) na
-- aplicação. A aplicação define a variável de sessão app.tenant_id a cada
-- conexão (ver TenantAwareDataSource). FORCE é obrigatório porque o usuário
-- da aplicação é o dono das tabelas, e donos ignoram RLS por padrão.
--
-- Quando app.tenant_id está vazio/indefinido, o acesso é irrestrito — esse
-- modo só é usado pela aplicação em dois fluxos deliberadamente anônimos:
-- busca de usuário por e-mail no login, e criação do primeiro usuário ao
-- cadastrar um novo tenant.
ALTER TABLE users ENABLE ROW LEVEL SECURITY;
ALTER TABLE users FORCE ROW LEVEL SECURITY;

CREATE POLICY tenant_isolation ON users
    USING (
        NULLIF(current_setting('app.tenant_id', true), '') IS NULL
        OR tenant_id = current_setting('app.tenant_id', true)::uuid
    )
    WITH CHECK (
        NULLIF(current_setting('app.tenant_id', true), '') IS NULL
        OR tenant_id = current_setting('app.tenant_id', true)::uuid
    );

ALTER TABLE refresh_tokens ENABLE ROW LEVEL SECURITY;
ALTER TABLE refresh_tokens FORCE ROW LEVEL SECURITY;

CREATE POLICY tenant_isolation ON refresh_tokens
    USING (
        NULLIF(current_setting('app.tenant_id', true), '') IS NULL
        OR tenant_id = current_setting('app.tenant_id', true)::uuid
        OR tenant_id IS NULL
    )
    WITH CHECK (
        NULLIF(current_setting('app.tenant_id', true), '') IS NULL
        OR tenant_id = current_setting('app.tenant_id', true)::uuid
        OR tenant_id IS NULL
    );

-- Bootstrap: primeiro administrador da plataforma. Senha "changeme123" —
-- TROCAR imediatamente em produção (será substituído por um fluxo de setup
-- dedicado em uma fase futura). Hash BCrypt gerado offline.
INSERT INTO users (id, tenant_id, name, email, password_hash, role, status)
VALUES (
    gen_random_uuid(),
    NULL,
    'Administrador da Plataforma',
    'admin@crm-imobiliario.local',
    '$2a$10$We1GqmDud4KCq7TiWfGGPuXGRySxn2WMOOUjit73sZmRr6RHaXI5O',
    'PLATFORM_ADMIN',
    'ACTIVE'
);
