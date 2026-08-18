-- Núcleo do agente de IA conversacional (WhatsApp, primeiro atendimento).
-- pgvector precisa da imagem pgvector/pgvector:pg16 (ver docker-compose.yml).
CREATE EXTENSION IF NOT EXISTS vector;

ALTER TABLE whatsapp_instances ADD COLUMN ai_agent_enabled boolean NOT NULL DEFAULT false;

-- handed_off_at é a fonte única de verdade de quem atende a conversa agora:
-- NULL + instância com IA ligada = a IA responde; não-NULL = humano responde
-- (seja porque um corretor assumiu manualmente, seja porque a própria IA
-- decidiu transferir após qualificar o lead). ai_failure_count é a rede de
-- segurança contra falhas repetidas da IA (ver ConversationAgentProcessor) —
-- zera a cada turno bem-sucedido, força handoff depois de 3 falhas seguidas.
ALTER TABLE whatsapp_conversations ADD COLUMN client_id uuid REFERENCES clients (id);
ALTER TABLE whatsapp_conversations ADD COLUMN handed_off_at timestamptz;
ALTER TABLE whatsapp_conversations ADD COLUMN ai_failure_count int NOT NULL DEFAULT 0;
CREATE INDEX idx_whatsapp_conversations_client_id ON whatsapp_conversations (client_id);

ALTER TABLE whatsapp_messages ADD COLUMN ai_generated boolean NOT NULL DEFAULT false;

-- Memória durável por CLIENTE (não por lead) — sobrevive a leads fechados e
-- recriados, para reconhecer quem já conversou antes mesmo em um novo
-- atendimento. structured_preferences guarda um JSON serializado como texto
-- (sem tipo jsonb: nada no projeto consulta dentro dele via SQL nesta fase).
CREATE TABLE client_ai_memory (
    id                     uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id              uuid NOT NULL REFERENCES tenants (id),
    client_id              uuid NOT NULL REFERENCES clients (id) ON DELETE CASCADE,
    summary                text,
    structured_preferences text,
    last_interaction_at    timestamptz,
    created_at             timestamptz NOT NULL DEFAULT now(),
    updated_at             timestamptz NOT NULL DEFAULT now(),
    UNIQUE (client_id)
);
CREATE INDEX idx_client_ai_memory_tenant_id ON client_ai_memory (tenant_id);

ALTER TABLE client_ai_memory ENABLE ROW LEVEL SECURITY;
ALTER TABLE client_ai_memory FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON client_ai_memory
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);

-- Snapshots de memória embedados, sempre INSERIDOS (nunca sobrescritos) a
-- cada resumo materialmente diferente — preserva contexto histórico (ex.:
-- queria apartamento há 6 meses, hoje quer casa) em vez de apagar com upsert.
CREATE TABLE client_memory_embeddings (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id  uuid NOT NULL REFERENCES tenants (id),
    client_id  uuid NOT NULL REFERENCES clients (id) ON DELETE CASCADE,
    content    text NOT NULL,
    embedding  vector(1536) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_client_memory_embeddings_client_id ON client_memory_embeddings (client_id);
-- HNSW: bom recall/latência sem exigir dados de treino prévios como o
-- ivfflat pede — o volume por cliente aqui é sempre pequeno.
CREATE INDEX idx_client_memory_embeddings_vector ON client_memory_embeddings
    USING hnsw (embedding vector_cosine_ops);

ALTER TABLE client_memory_embeddings ENABLE ROW LEVEL SECURITY;
ALTER TABLE client_memory_embeddings FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON client_memory_embeddings
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);
