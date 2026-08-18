-- Fase 5: captura automática de leads via webhook/importação. `webhook_token`
-- identifica o tenant em requisições públicas não autenticadas (a segurança
-- vem do token ser um segredo longo e aleatório, não de RLS/JWT — ver
-- WebhookIngestionController). `lead_ingestion_logs` é o registro auditável
-- de cada tentativa de ingestão, já que a criação do lead em si acontece de
-- forma assíncrona (fila RabbitMQ) e o chamador externo não tem outra forma
-- de saber o que aconteceu com o payload que enviou.

ALTER TABLE tenants
    ADD COLUMN webhook_token varchar(64) UNIQUE;

CREATE TABLE lead_ingestion_logs (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       uuid NOT NULL REFERENCES tenants (id),
    source          varchar(20) NOT NULL,
    integration     varchar(30) NOT NULL,
    status          varchar(20) NOT NULL DEFAULT 'QUEUED',
    payload         text NOT NULL,
    error_message   varchar(1000),
    lead_id         uuid REFERENCES leads (id),
    created_at      timestamptz NOT NULL DEFAULT now(),
    processed_at    timestamptz
);
CREATE INDEX idx_lead_ingestion_logs_tenant_id ON lead_ingestion_logs (tenant_id, created_at DESC);

ALTER TABLE lead_ingestion_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE lead_ingestion_logs FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON lead_ingestion_logs
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);
