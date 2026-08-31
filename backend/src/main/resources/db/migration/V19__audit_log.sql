-- Trilha de auditoria única e imutável: "quem fez o quê", correlacionada por
-- X-Request-Id. Uma linha por mutação nas entidades sensíveis (lead, usuário,
-- permissão, campanha, toggle de IA, config de integração, regra de
-- distribuição). Ver docs/PLAN-auditoria.md.
--
-- Modelo: api_audit_log do DeskcommCRM. Imutabilidade NO SCHEMA, não só na
-- prosa:
--   1. crm_app (role de runtime) recebe só INSERT + SELECT — o REVOKE abaixo
--      tira o UPDATE/DELETE que o ALTER DEFAULT PRIVILEGES da V17 concedeu.
--   2. RLS com política de INSERT e de SELECT, e NENHUMA de UPDATE/DELETE —
--      com RLS ligada isso é negação por omissão.
-- Sem trigger, sem coluna updated_at, sem flag de bypass.
--
-- Retenção: DELETE em lote por uma função SECURITY DEFINER com piso interno
-- de 90 dias (não particiona — mesma escolha do DeskcommCRM: a função definer
-- resolve "quem tem dono não sai" sem segundo role nem bypass).

CREATE TABLE audit_log (
    id                       uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id                uuid         NOT NULL REFERENCES tenants (id),
    actor_user_id            uuid         REFERENCES users (id),      -- NULL = ator de sistema
    actor_role               varchar(30)  NOT NULL,                   -- Role enum + SYSTEM/AUTOMATION/WEBHOOK
    acting_as_platform_admin boolean      NOT NULL DEFAULT false,
    action                   varchar(60)  NOT NULL,                   -- AuditAction (código pontilhado)
    resource_type            varchar(40)  NOT NULL,
    resource_id              uuid,
    summary                  varchar(500) NOT NULL,
    before                   jsonb,                                   -- só os campos que mudaram, PII mascarada
    after                    jsonb,
    metadata                 jsonb        NOT NULL DEFAULT '{}',      -- contexto extra (ex.: hash de e-mail em login falho)
    request_id               varchar(64),                             -- X-Request-Id sanitizado (NÃO uuid: é client-controlled)
    ip                       varchar(64),
    user_agent               varchar(400),
    created_at               timestamptz  NOT NULL DEFAULT now()
);

-- "últimos eventos do tenant" (padrão da tela) e os filtros por ator/recurso/
-- ação. request_id fecha o loop com os logs. created_at puro serve o expurgo.
CREATE INDEX idx_audit_log_tenant_created ON audit_log (tenant_id, created_at DESC);
CREATE INDEX idx_audit_log_actor          ON audit_log (tenant_id, actor_user_id, created_at DESC);
CREATE INDEX idx_audit_log_resource       ON audit_log (tenant_id, resource_type, resource_id, created_at DESC);
CREATE INDEX idx_audit_log_action         ON audit_log (tenant_id, action, created_at DESC);
CREATE INDEX idx_audit_log_request        ON audit_log (tenant_id, request_id);
CREATE INDEX idx_audit_log_created_at     ON audit_log (created_at);

-- Imutabilidade (1): a V17 fez ALTER DEFAULT PRIVILEGES concedendo os 4 DMLs
-- a ${app_db_user} para toda tabela nova. audit_log é append-only, então
-- desfazemos aqui. TRUNCATE nunca foi concedido, mas revogamos por garantia.
REVOKE UPDATE, DELETE, TRUNCATE ON audit_log FROM ${app_db_user};
REVOKE UPDATE, DELETE, TRUNCATE ON audit_log FROM PUBLIC;

-- Imutabilidade (2) + isolamento: RLS FORCE, no padrão do projeto.
ALTER TABLE audit_log ENABLE ROW LEVEL SECURITY;
ALTER TABLE audit_log FORCE ROW LEVEL SECURITY;

-- INSERT: a linha tem que ser do tenant no contexto. Sem escape de tenant
-- vazio — todo registro de auditoria nasce dentro de um tenant (o AuditService
-- lê do TenantContext). Um INSERT sem tenant na sessão é bug e deve falhar.
CREATE POLICY audit_log_insert ON audit_log
    FOR INSERT
    WITH CHECK (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid);

-- SELECT: PLATFORM_ADMIN roda com tenant vazio no contexto e enxerga tudo
-- (a rota /platform/audit é protegida por hasRole); os demais só o próprio
-- tenant. Predicado positivo, não "vazio = tudo por acidente".
CREATE POLICY audit_log_select ON audit_log
    FOR SELECT
    USING (
        NULLIF(current_setting('app.tenant_id', true), '') IS NULL
        OR tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid
    );

-- Sem CREATE POLICY para UPDATE/DELETE: com RLS ligada, ausência de política
-- permissiva = negado para todos (inclusive quem ainda tivesse o privilégio).

-- Retenção / expurgo na fronteira. SECURITY DEFINER: roda como o dono
-- (crm_user), que tem DELETE; ${app_db_user} não tem e não ganha aqui — só o
-- direito de CHAMAR a função. Cinco travas (padrão DeskcommCRM):
--   (a) sem seletor de linha — o único predicado é created_at < now() - N;
--   (b) piso de 90 dias DENTRO da função: nem quem chama com p_retention_days=0
--       apaga rastro recente;
--   (c) EXECUTE revogado de PUBLIC, concedido só a ${app_db_user};
--   (d) não amplia o raio de quem já podia deletar (o dono);
--   (e) o AuditRetentionJob registra o próprio expurgo em audit_log (a linha
--       nova é justamente a que a próxima chamada não alcança).
CREATE OR REPLACE FUNCTION fn_expurgar_auditoria_vencida(
    p_retention_days int DEFAULT 730,
    p_limit int DEFAULT 5000
) RETURNS int
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_days    int := greatest(coalesce(p_retention_days, 730), 90);
    v_limit   int := least(greatest(coalesce(p_limit, 5000), 1), 50000);
    v_deleted int;
BEGIN
    WITH vencidas AS (
        SELECT id
          FROM audit_log
         WHERE created_at < now() - make_interval(days => v_days)
         ORDER BY created_at
         LIMIT v_limit
    )
    DELETE FROM audit_log a USING vencidas v WHERE a.id = v.id;
    GET DIAGNOSTICS v_deleted = ROW_COUNT;
    RETURN v_deleted;
END
$$;

REVOKE EXECUTE ON FUNCTION fn_expurgar_auditoria_vencida(int, int) FROM PUBLIC;
GRANT  EXECUTE ON FUNCTION fn_expurgar_auditoria_vencida(int, int) TO ${app_db_user};

-- AUDIT_VIEW: nova permissão, atribuída a TENANT_ADMIN em RolePermissions.
-- (só documentação aqui — o enum de permissões vive no código.)
