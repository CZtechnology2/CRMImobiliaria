-- Fase 7: integração WhatsApp via Evolution API (gateway self-hosted que fala
-- com o WhatsApp Web multi-device). `evolution_instance_name` é o nome
-- enviado à Evolution API (precisa ser único no servidor Evolution inteiro,
-- por isso prefixado com o tenant na aplicação); `webhook_token` identifica a
-- instância nas requisições públicas que a Evolution API envia de volta —
-- mesmo padrão de segurança do `webhook_token` de leads da Fase 5 (segredo
-- longo na URL, sem JWT, já que quem chama é um serviço externo).
-- `whatsapp_conversations` tem uma linha por número de contato por instância;
-- pode ou não estar vinculada a um lead (mensagens de números desconhecidos
-- chegam sem vínculo até alguém linkar manualmente).

-- SEM RLS de propósito, igual à tabela `tenants`: o webhook da Evolution API
-- chega identificando apenas o `webhook_token` da instância, antes de
-- qualquer TenantContext existir — é a mesma "âncora" que resolve quem é o
-- tenant, então não pode depender de RLS para ser lida. A partir do momento
-- em que a instância é resolvida, TenantContext.set(instance.tenantId()) é
-- chamado e todas as tabelas seguintes (conversas, mensagens) têm RLS normal.
-- O isolamento por tenant aqui é garantido manualmente pelo service
-- (findAllByTenantId/findByIdAndTenantId em toda leitura autenticada).
CREATE TABLE whatsapp_instances (
    id                       uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id                uuid NOT NULL REFERENCES tenants (id),
    name                     varchar(200) NOT NULL,
    evolution_instance_name  varchar(150) NOT NULL UNIQUE,
    phone_number             varchar(20),
    status                   varchar(20) NOT NULL DEFAULT 'CONNECTING',
    qr_code_base64           text,
    webhook_token            varchar(64) NOT NULL UNIQUE,
    last_connected_at        timestamptz,
    created_at               timestamptz NOT NULL DEFAULT now(),
    updated_at               timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_whatsapp_instances_tenant_id ON whatsapp_instances (tenant_id);

CREATE TABLE whatsapp_conversations (
    id                    uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id             uuid NOT NULL REFERENCES tenants (id),
    instance_id           uuid NOT NULL REFERENCES whatsapp_instances (id) ON DELETE CASCADE,
    contact_phone         varchar(20) NOT NULL,
    contact_name          varchar(200),
    lead_id               uuid REFERENCES leads (id),
    responsible_user_id   uuid REFERENCES users (id),
    last_message_at       timestamptz,
    created_at            timestamptz NOT NULL DEFAULT now(),
    UNIQUE (instance_id, contact_phone)
);
CREATE INDEX idx_whatsapp_conversations_tenant_id ON whatsapp_conversations (tenant_id);
CREATE INDEX idx_whatsapp_conversations_lead_id ON whatsapp_conversations (lead_id);

ALTER TABLE whatsapp_conversations ENABLE ROW LEVEL SECURITY;
ALTER TABLE whatsapp_conversations FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON whatsapp_conversations
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);

CREATE TABLE whatsapp_messages (
    id                    uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id             uuid NOT NULL REFERENCES tenants (id),
    conversation_id       uuid NOT NULL REFERENCES whatsapp_conversations (id) ON DELETE CASCADE,
    direction             varchar(10) NOT NULL,
    content               text NOT NULL,
    status                varchar(20) NOT NULL,
    evolution_message_id  varchar(150),
    sender_user_id        uuid REFERENCES users (id),
    created_at            timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_whatsapp_messages_conversation_id ON whatsapp_messages (conversation_id, created_at);

ALTER TABLE whatsapp_messages ENABLE ROW LEVEL SECURITY;
ALTER TABLE whatsapp_messages FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON whatsapp_messages
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);

CREATE TABLE whatsapp_templates (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id    uuid NOT NULL REFERENCES tenants (id),
    title        varchar(200) NOT NULL,
    content      text NOT NULL,
    created_at   timestamptz NOT NULL DEFAULT now(),
    updated_at   timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_whatsapp_templates_tenant_id ON whatsapp_templates (tenant_id);

ALTER TABLE whatsapp_templates ENABLE ROW LEVEL SECURITY;
ALTER TABLE whatsapp_templates FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON whatsapp_templates
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);

CREATE TABLE whatsapp_auto_reply_rules (
    id                uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id         uuid NOT NULL REFERENCES tenants (id),
    instance_id       uuid REFERENCES whatsapp_instances (id) ON DELETE CASCADE,
    trigger_type      varchar(20) NOT NULL,
    keyword           varchar(200),
    response_message  text NOT NULL,
    active            boolean NOT NULL DEFAULT true,
    created_at        timestamptz NOT NULL DEFAULT now(),
    updated_at        timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_whatsapp_auto_reply_rules_tenant_id ON whatsapp_auto_reply_rules (tenant_id);

ALTER TABLE whatsapp_auto_reply_rules ENABLE ROW LEVEL SECURITY;
ALTER TABLE whatsapp_auto_reply_rules FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON whatsapp_auto_reply_rules
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);

CREATE TABLE whatsapp_bulk_campaigns (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id           uuid NOT NULL REFERENCES tenants (id),
    instance_id         uuid NOT NULL REFERENCES whatsapp_instances (id),
    name                varchar(200) NOT NULL,
    message_content     text NOT NULL,
    status              varchar(20) NOT NULL DEFAULT 'QUEUED',
    total_recipients    int NOT NULL DEFAULT 0,
    sent_count          int NOT NULL DEFAULT 0,
    failed_count        int NOT NULL DEFAULT 0,
    created_by_user_id  uuid NOT NULL REFERENCES users (id),
    created_at          timestamptz NOT NULL DEFAULT now(),
    completed_at        timestamptz
);
CREATE INDEX idx_whatsapp_bulk_campaigns_tenant_id ON whatsapp_bulk_campaigns (tenant_id);

ALTER TABLE whatsapp_bulk_campaigns ENABLE ROW LEVEL SECURITY;
ALTER TABLE whatsapp_bulk_campaigns FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON whatsapp_bulk_campaigns
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);

CREATE TABLE whatsapp_bulk_recipients (
    id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id      uuid NOT NULL REFERENCES tenants (id),
    campaign_id    uuid NOT NULL REFERENCES whatsapp_bulk_campaigns (id) ON DELETE CASCADE,
    lead_id        uuid REFERENCES leads (id),
    phone          varchar(20) NOT NULL,
    status         varchar(20) NOT NULL DEFAULT 'PENDING',
    error_message  varchar(500),
    sent_at        timestamptz
);
CREATE INDEX idx_whatsapp_bulk_recipients_campaign_id ON whatsapp_bulk_recipients (campaign_id);

ALTER TABLE whatsapp_bulk_recipients ENABLE ROW LEVEL SECURITY;
ALTER TABLE whatsapp_bulk_recipients FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON whatsapp_bulk_recipients
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);
