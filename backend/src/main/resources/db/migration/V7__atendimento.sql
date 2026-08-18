-- Fase 6: atendimento (chat interno, agenda/compromissos com lembretes,
-- tarefas com checklist e alertas de follow-up). Sem WebSocket ainda (isso é
-- a Fase 8) — chat e notificações são consumidos via polling pelo frontend,
-- seguindo o mesmo padrão já usado no log de ingestão da Fase 5. Lembretes de
-- compromisso e alertas de follow-up rodam via job agendado (pacote jobs/)
-- que varre todos os tenants — fora de uma requisição HTTP não existe
-- TenantContext automático, então o job precisa defini-lo manualmente por
-- tenant. `calendar_token` em `users` habilita uma URL de assinatura .ics por
-- corretor (Google Calendar/Outlook conseguem importar via "assinar por
-- URL"), evitando a complexidade de uma integração OAuth completa que
-- exigiria credenciais de app que não temos neste projeto.

ALTER TABLE users
    ADD COLUMN calendar_token varchar(64) UNIQUE;

CREATE TABLE appointments (
    id                       uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id                uuid NOT NULL REFERENCES tenants (id),
    type                     varchar(20) NOT NULL,
    title                    varchar(200) NOT NULL,
    description              varchar(2000),
    start_at                 timestamptz NOT NULL,
    end_at                   timestamptz,
    location                 varchar(300),
    lead_id                  uuid REFERENCES leads (id),
    client_id                uuid REFERENCES clients (id),
    property_id              uuid REFERENCES properties (id),
    responsible_user_id      uuid NOT NULL REFERENCES users (id),
    status                   varchar(20) NOT NULL DEFAULT 'SCHEDULED',
    reminder_minutes_before  int DEFAULT 30,
    reminder_sent_at         timestamptz,
    outcome                  varchar(2000),
    created_by_user_id       uuid NOT NULL REFERENCES users (id),
    created_at               timestamptz NOT NULL DEFAULT now(),
    updated_at               timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_appointments_tenant_id ON appointments (tenant_id);
CREATE INDEX idx_appointments_responsible_start ON appointments (tenant_id, responsible_user_id, start_at);
CREATE INDEX idx_appointments_lead_id ON appointments (lead_id);
CREATE INDEX idx_appointments_reminder ON appointments (status, reminder_sent_at, start_at);

ALTER TABLE appointments ENABLE ROW LEVEL SECURITY;
ALTER TABLE appointments FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON appointments
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);

CREATE TABLE tasks (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id           uuid NOT NULL REFERENCES tenants (id),
    title               varchar(200) NOT NULL,
    description         varchar(2000),
    due_at              timestamptz,
    status              varchar(20) NOT NULL DEFAULT 'PENDING',
    assigned_user_id    uuid NOT NULL REFERENCES users (id),
    lead_id             uuid REFERENCES leads (id),
    created_by_user_id  uuid NOT NULL REFERENCES users (id),
    completed_at        timestamptz,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_tasks_tenant_id ON tasks (tenant_id);
CREATE INDEX idx_tasks_assigned_due ON tasks (tenant_id, assigned_user_id, due_at);
CREATE INDEX idx_tasks_lead_id ON tasks (lead_id);

ALTER TABLE tasks ENABLE ROW LEVEL SECURITY;
ALTER TABLE tasks FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON tasks
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);

CREATE TABLE task_checklist_items (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   uuid NOT NULL REFERENCES tenants (id),
    task_id     uuid NOT NULL REFERENCES tasks (id) ON DELETE CASCADE,
    text        varchar(300) NOT NULL,
    done        boolean NOT NULL DEFAULT false,
    position    int NOT NULL DEFAULT 0
);
CREATE INDEX idx_task_checklist_items_task_id ON task_checklist_items (task_id, position);

ALTER TABLE task_checklist_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE task_checklist_items FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON task_checklist_items
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);

CREATE TABLE chat_conversations (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id           uuid NOT NULL REFERENCES tenants (id),
    type                varchar(10) NOT NULL,
    name                varchar(200),
    created_by_user_id  uuid NOT NULL REFERENCES users (id),
    created_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_chat_conversations_tenant_id ON chat_conversations (tenant_id);

ALTER TABLE chat_conversations ENABLE ROW LEVEL SECURITY;
ALTER TABLE chat_conversations FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON chat_conversations
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);

CREATE TABLE chat_participants (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       uuid NOT NULL REFERENCES tenants (id),
    conversation_id uuid NOT NULL REFERENCES chat_conversations (id) ON DELETE CASCADE,
    user_id         uuid NOT NULL REFERENCES users (id),
    joined_at       timestamptz NOT NULL DEFAULT now(),
    last_read_at    timestamptz,
    UNIQUE (conversation_id, user_id)
);
CREATE INDEX idx_chat_participants_conversation_id ON chat_participants (conversation_id);
CREATE INDEX idx_chat_participants_user_id ON chat_participants (user_id);

ALTER TABLE chat_participants ENABLE ROW LEVEL SECURITY;
ALTER TABLE chat_participants FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON chat_participants
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);

CREATE TABLE chat_messages (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       uuid NOT NULL REFERENCES tenants (id),
    conversation_id uuid NOT NULL REFERENCES chat_conversations (id) ON DELETE CASCADE,
    sender_user_id  uuid NOT NULL REFERENCES users (id),
    content         varchar(4000) NOT NULL,
    created_at      timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_chat_messages_conversation_id ON chat_messages (conversation_id, created_at);

ALTER TABLE chat_messages ENABLE ROW LEVEL SECURITY;
ALTER TABLE chat_messages FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON chat_messages
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);

CREATE TABLE notifications (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       uuid NOT NULL REFERENCES tenants (id),
    user_id         uuid NOT NULL REFERENCES users (id),
    type            varchar(30) NOT NULL,
    title           varchar(200) NOT NULL,
    message         varchar(1000) NOT NULL,
    lead_id         uuid REFERENCES leads (id),
    appointment_id  uuid REFERENCES appointments (id),
    is_read         boolean NOT NULL DEFAULT false,
    created_at      timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_notifications_user_unread ON notifications (tenant_id, user_id, is_read, created_at DESC);

ALTER TABLE notifications ENABLE ROW LEVEL SECURITY;
ALTER TABLE notifications FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON notifications
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);
