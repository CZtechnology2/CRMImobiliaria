-- Fase 10: motor de automações visuais (gatilho -> condição -> ação).
-- definition/context/input/output guardam JSON serializado como texto, sem
-- tipo jsonb, seguindo o mesmo precedente de client_ai_memory (V13): nada
-- consulta dentro desses campos via SQL nesta fase.

CREATE TABLE automation_flows (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id    uuid NOT NULL REFERENCES tenants (id),
    name         text NOT NULL,
    description  text,
    trigger_type varchar(30) NOT NULL,
    active       boolean NOT NULL DEFAULT false,
    definition   text NOT NULL,
    created_at   timestamptz NOT NULL DEFAULT now(),
    updated_at   timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_automation_flows_trigger_lookup ON automation_flows (tenant_id, trigger_type, active);

ALTER TABLE automation_flows ENABLE ROW LEVEL SECURITY;
ALTER TABLE automation_flows FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON automation_flows
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);

-- current_node_id/context/resume_at só são usados quando status = WAITING
-- (ação "esperar tempo"): o AutomationResumeJob varre por resume_at vencido
-- e retoma a execução a partir do node registrado ali (ver AutomationEngineProcessor).
CREATE TABLE automation_executions (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id        uuid NOT NULL REFERENCES tenants (id),
    flow_id          uuid NOT NULL REFERENCES automation_flows (id) ON DELETE CASCADE,
    trigger_type     varchar(30) NOT NULL,
    entity_id        uuid NOT NULL,
    status           varchar(20) NOT NULL,
    current_node_id  text,
    context          text,
    started_at       timestamptz NOT NULL DEFAULT now(),
    resume_at        timestamptz,
    finished_at      timestamptz,
    error            text
);
CREATE INDEX idx_automation_executions_flow ON automation_executions (flow_id, started_at DESC);
CREATE INDEX idx_automation_executions_resume ON automation_executions (tenant_id, status, resume_at);

ALTER TABLE automation_executions ENABLE ROW LEVEL SECURITY;
ALTER TABLE automation_executions FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON automation_executions
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);

CREATE TABLE automation_execution_steps (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id    uuid NOT NULL REFERENCES tenants (id),
    execution_id uuid NOT NULL REFERENCES automation_executions (id) ON DELETE CASCADE,
    node_id      text NOT NULL,
    node_type    varchar(20) NOT NULL,
    status       varchar(20) NOT NULL,
    input        text,
    output       text,
    error        text,
    started_at   timestamptz NOT NULL DEFAULT now(),
    finished_at  timestamptz
);
CREATE INDEX idx_automation_execution_steps_execution ON automation_execution_steps (execution_id, started_at);

ALTER TABLE automation_execution_steps ENABLE ROW LEVEL SECURITY;
ALTER TABLE automation_execution_steps FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON automation_execution_steps
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);
