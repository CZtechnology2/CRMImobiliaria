-- Retry de webhook (Facebook Lead Ads, portais) no mesmo instante, ou com
-- payload levemente diferente (ex.: outro nome de campo, mesma pessoa), fura
-- a deduplicação por conteúdo (telefone/e-mail) que já existe em
-- LeadIngestionProcessor — aquela roda de forma assíncrona, na fila, e
-- compara valores normalizados; não é garantia contra reentrega do mesmo
-- evento. Esta tabela é uma trava de idempotência separada, verificada de
-- forma síncrona ANTES de publicar na fila, e não depende de normalização de
-- conteúdo — só da identidade do evento em si (ver
-- IngestionIdempotencyService).
--
-- ingestion_log_id começa nulo (a reserva do external_id acontece antes do
-- LeadIngestionLog existir, para poder usar 23505 como sinal de "já vi
-- este evento") e é preenchido logo em seguida, na mesma transação que cria
-- o log — nulo depois disso só numa janela de corrida extremamente estreita
-- (exceção não esperada entre a reserva e o preenchimento).
CREATE TABLE ingestion_idempotency (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id        uuid NOT NULL REFERENCES tenants (id),
    channel          varchar(30) NOT NULL,
    external_id      varchar(255) NOT NULL,
    ingestion_log_id uuid REFERENCES lead_ingestion_logs (id),
    created_at       timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uq_ingestion_idempotency UNIQUE (tenant_id, channel, external_id)
);
CREATE INDEX idx_ingestion_idempotency_log ON ingestion_idempotency (ingestion_log_id);

-- Mesmo padrão de lead_ingestion_logs (V6): tabela alimentada pelo caminho
-- síncrono de webhook público, que resolve o tenant pelo webhook_token, não
-- por JWT/TenantContext — a policy de RLS abaixo segue a mesma convenção do
-- restante do schema multi-tenant, mas hoje não é ela quem garante o
-- isolamento nesse caminho específico (ver comentário equivalente na V6).
ALTER TABLE ingestion_idempotency ENABLE ROW LEVEL SECURITY;
ALTER TABLE ingestion_idempotency FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON ingestion_idempotency
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);
