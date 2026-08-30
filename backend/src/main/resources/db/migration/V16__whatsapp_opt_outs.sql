-- Descadastro (opt-out) de WhatsApp — exigência legal para disparo em massa
-- (CDC + LGPD) e a principal causa de banimento de número. Um contato que
-- responde uma palavra de descadastro (ver OptOutKeywordDetector) entra
-- aqui e nenhum envio automatizado (campanha, automação, agente de IA)
-- chega mais a ele — ver WhatsAppOptOutGuard.
CREATE TABLE whatsapp_opt_outs (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id  uuid NOT NULL REFERENCES tenants (id),
    phone      varchar(30) NOT NULL,
    reason     text,
    source     varchar(20) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uq_whatsapp_opt_outs_tenant_phone UNIQUE (tenant_id, phone)
);
CREATE INDEX idx_whatsapp_opt_outs_tenant ON whatsapp_opt_outs (tenant_id, created_at DESC);

ALTER TABLE whatsapp_opt_outs ENABLE ROW LEVEL SECURITY;
ALTER TABLE whatsapp_opt_outs FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON whatsapp_opt_outs
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);
