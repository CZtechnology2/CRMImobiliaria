-- Fase 3: pipeline Kanban configurável por tenant + motor de distribuição de
-- leads. Segue o mesmo padrão de RLS estrita das tabelas da Fase 2.

CREATE TABLE pipeline_stages (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   uuid NOT NULL REFERENCES tenants (id),
    name        varchar(100) NOT NULL,
    position    int NOT NULL DEFAULT 0,
    color       varchar(7) NOT NULL DEFAULT '#6b7280',
    is_default  boolean NOT NULL DEFAULT false,
    is_won      boolean NOT NULL DEFAULT false,
    is_lost     boolean NOT NULL DEFAULT false,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_pipeline_stages_tenant_id ON pipeline_stages (tenant_id, position);

CREATE TABLE distribution_rules (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id               uuid NOT NULL REFERENCES tenants (id),
    name                    varchar(150) NOT NULL,
    strategy                varchar(30) NOT NULL,
    priority                int NOT NULL DEFAULT 0,
    active                  boolean NOT NULL DEFAULT true,
    require_city_match      boolean NOT NULL DEFAULT false,
    require_availability    boolean NOT NULL DEFAULT false,
    source_filter           varchar(20),
    property_type_filter    varchar(20),
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_distribution_rules_tenant_id ON distribution_rules (tenant_id, priority);

-- Pool explícito de corretores elegíveis para uma regra. Vazio = qualquer
-- usuário ACTIVE com papel AGENT no tenant (ver LeadDistributionEngine).
CREATE TABLE distribution_rule_agents (
    rule_id uuid NOT NULL REFERENCES distribution_rules (id) ON DELETE CASCADE,
    user_id uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    PRIMARY KEY (rule_id, user_id)
);

ALTER TABLE leads
    ADD COLUMN pipeline_stage_id  uuid REFERENCES pipeline_stages (id),
    ADD COLUMN stage_position     int,
    ADD COLUMN distributed_at     timestamptz,
    ADD COLUMN distribution_rule_id uuid REFERENCES distribution_rules (id);
CREATE INDEX idx_leads_pipeline_stage_id ON leads (tenant_id, pipeline_stage_id);

ALTER TABLE users
    ADD COLUMN city                        varchar(255),
    ADD COLUMN available_for_distribution  boolean NOT NULL DEFAULT true;

ALTER TABLE clients
    ADD COLUMN favorite_agent_id uuid REFERENCES users (id);

-- Row-Level Security

ALTER TABLE pipeline_stages ENABLE ROW LEVEL SECURITY;
ALTER TABLE pipeline_stages FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON pipeline_stages
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);

ALTER TABLE distribution_rules ENABLE ROW LEVEL SECURITY;
ALTER TABLE distribution_rules FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON distribution_rules
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);

-- distribution_rule_agents não tem tenant_id próprio; a política verifica o
-- tenant através da regra à qual o vínculo pertence (mesmo padrão de lead_tags).
ALTER TABLE distribution_rule_agents ENABLE ROW LEVEL SECURITY;
ALTER TABLE distribution_rule_agents FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON distribution_rule_agents
    USING (EXISTS (
        SELECT 1 FROM distribution_rules r
        WHERE r.id = distribution_rule_agents.rule_id
        AND r.tenant_id = current_setting('app.tenant_id', true)::uuid
    ))
    WITH CHECK (EXISTS (
        SELECT 1 FROM distribution_rules r
        WHERE r.id = distribution_rule_agents.rule_id
        AND r.tenant_id = current_setting('app.tenant_id', true)::uuid
    ));
