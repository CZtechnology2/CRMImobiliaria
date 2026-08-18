-- Fase 9: Inteligência Artificial (OpenAI, camada abstrata via AiClient).
-- `leads.score` já existe desde a Fase 2 sem cálculo real (comentário no
-- roadmap: "lead score (campo, sem IA ainda)") — esta fase passa a
-- preenchê-lo de fato via LLM, junto com o resto do raciocínio da IA.
ALTER TABLE leads ADD COLUMN ai_sell_chance_percent integer;
ALTER TABLE leads ADD COLUMN ai_score_reasoning text;
ALTER TABLE leads ADD COLUMN ai_suggested_agent_user_id uuid REFERENCES users (id);
ALTER TABLE leads ADD COLUMN ai_suggested_agent_reasoning text;
ALTER TABLE leads ADD COLUMN ai_analyzed_at timestamptz;

-- Sugestões de imóveis compatíveis por lead, geradas pela IA a partir de uma
-- lista de candidatos já filtrada deterministicamente (cidade/tipo/preço) —
-- a IA só ranqueia e justifica, nunca inventa um imóvel fora da lista.
CREATE TABLE lead_ai_property_suggestions (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id     uuid NOT NULL REFERENCES tenants (id),
    lead_id       uuid NOT NULL REFERENCES leads (id) ON DELETE CASCADE,
    property_id   uuid NOT NULL REFERENCES properties (id) ON DELETE CASCADE,
    position      int NOT NULL,
    reasoning     text,
    created_at    timestamptz NOT NULL DEFAULT now(),
    UNIQUE (lead_id, property_id)
);
CREATE INDEX idx_lead_ai_property_suggestions_lead_id ON lead_ai_property_suggestions (lead_id);

ALTER TABLE lead_ai_property_suggestions ENABLE ROW LEVEL SECURITY;
ALTER TABLE lead_ai_property_suggestions FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON lead_ai_property_suggestions
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);

-- Análise de sentimento/urgência em mensagens de WhatsApp recebidas.
ALTER TABLE whatsapp_messages ADD COLUMN sentiment varchar(20);
ALTER TABLE whatsapp_messages ADD COLUMN urgency varchar(20);

-- Resumo diário/semanal gerado por IA, por tenant. `reference_date` é o dia
-- (resumo DAILY) ou a segunda-feira da semana (resumo WEEKLY) a que o
-- resumo se refere — permite cache/reconsulta sem gerar de novo a cada
-- chamada (1 chamada à OpenAI por tenant por dia/semana, não por request).
CREATE TABLE ai_summaries (
    id                uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id         uuid NOT NULL REFERENCES tenants (id),
    period            varchar(10) NOT NULL,
    reference_date    date NOT NULL,
    content           text NOT NULL,
    created_at        timestamptz NOT NULL DEFAULT now(),
    UNIQUE (tenant_id, period, reference_date)
);
CREATE INDEX idx_ai_summaries_tenant_id ON ai_summaries (tenant_id);

ALTER TABLE ai_summaries ENABLE ROW LEVEL SECURITY;
ALTER TABLE ai_summaries FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON ai_summaries
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);
