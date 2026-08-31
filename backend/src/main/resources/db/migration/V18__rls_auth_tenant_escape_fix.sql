-- Corrige o "escape de tenant vazio" das políticas de RLS de users e
-- refresh_tokens.
--
-- O BUG: a V2 escreveu o escape como
--     NULLIF(current_setting('app.tenant_id', true), '') IS NULL
--     OR tenant_id = current_setting('app.tenant_id', true)::uuid
-- A segunda cláusula faz `''::uuid` quando não há tenant na sessão. Num SELECT
-- solto o `OR` curto-circuita e nada acontece — mas dentro de uma política de
-- RLS o planejador do Postgres constant-folda `current_setting(...)::uuid`
-- (função STABLE) na fase de planejamento, ANTES do short-circuit, e isso
-- lança `ERROR: invalid input syntax for type uuid: ""`.
--
-- Nunca apareceu porque até agora a aplicação conectava como superuser
-- (bypassrls) e a política jamais era avaliada. Com a role restrita crm_app
-- (V17), `POST /auth/register-tenant` e `/auth/login` quebram no primeiro
-- `SELECT ... FROM users WHERE email = ?` (roda sem tenant, de propósito).
--
-- A CORREÇÃO: envolver o cast em NULLIF(..., '') também na segunda cláusula.
-- `NULL::uuid` é válido (dá NULL); só `''::uuid` estoura. Resultado:
--   sem tenant  -> 1ª cláusula true  -> acesso irrestrito (login/cadastro)
--   com tenant  -> 2ª cláusula compara normalmente -> isolado
--
-- Escopo deliberadamente mínimo: só users e refresh_tokens, as duas únicas
-- tabelas que a aplicação toca legitimamente sem tenant na sessão. As demais
-- tabelas tenant-scoped (V3 em diante) continuam na forma estrita de
-- propósito — lá, ausência de TenantContext é sempre bug, e um 500
-- barulhento é melhor que um vazamento entre tenants silencioso.

DROP POLICY tenant_isolation ON users;
CREATE POLICY tenant_isolation ON users
    USING (
        NULLIF(current_setting('app.tenant_id', true), '') IS NULL
        OR tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid
    )
    WITH CHECK (
        NULLIF(current_setting('app.tenant_id', true), '') IS NULL
        OR tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid
    );

DROP POLICY tenant_isolation ON refresh_tokens;
CREATE POLICY tenant_isolation ON refresh_tokens
    USING (
        NULLIF(current_setting('app.tenant_id', true), '') IS NULL
        OR tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid
        OR tenant_id IS NULL
    )
    WITH CHECK (
        NULLIF(current_setting('app.tenant_id', true), '') IS NULL
        OR tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid
        OR tenant_id IS NULL
    );
