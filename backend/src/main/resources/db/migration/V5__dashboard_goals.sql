-- Fase 4: metas mensais usadas pelo card "meta do mês" do dashboard. Métricas
-- em si (leads hoje/semana, conversão, funil, performance por corretor,
-- tempo de resposta, mapa de calor) são calculadas sob demanda via queries
-- agregadas sobre as tabelas existentes — não precisam de tabela própria.

CREATE TABLE tenant_goals (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id           uuid NOT NULL REFERENCES tenants (id),
    year_month          varchar(7) NOT NULL,
    target_won_count    int NOT NULL,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now(),
    UNIQUE (tenant_id, year_month)
);

ALTER TABLE tenant_goals ENABLE ROW LEVEL SECURITY;
ALTER TABLE tenant_goals FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON tenant_goals
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);
