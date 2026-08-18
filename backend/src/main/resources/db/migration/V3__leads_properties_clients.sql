-- Todas as tabelas desta migration são tenant-scoped e só são acessadas em
-- fluxos autenticados (nenhum endpoint público as toca ainda), então a
-- política de RLS aqui é estrita: sem o "bypass quando não definido" usado
-- em `users` para viabilizar o login.

CREATE TABLE clients (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   uuid NOT NULL REFERENCES tenants (id),
    name        varchar(255) NOT NULL,
    email       varchar(255),
    phone       varchar(30),
    document    varchar(32),
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_clients_tenant_id ON clients (tenant_id);

CREATE TABLE properties (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id               uuid NOT NULL REFERENCES tenants (id),
    title                   varchar(255) NOT NULL,
    description             text,
    type                    varchar(20) NOT NULL,
    status                  varchar(20) NOT NULL DEFAULT 'AVAILABLE',
    price                   numeric(14, 2),
    condominium_fee         numeric(14, 2),
    iptu                    numeric(14, 2),
    bedrooms                int,
    bathrooms               int,
    parking_spots           int,
    area_m2                 numeric(10, 2),
    address_street          varchar(255),
    address_number          varchar(20),
    address_neighborhood    varchar(255),
    address_city            varchar(255),
    address_state           varchar(2),
    address_zip_code        varchar(9),
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_properties_tenant_id ON properties (tenant_id);
CREATE INDEX idx_properties_status ON properties (tenant_id, status);

CREATE TABLE leads (
    id                          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id                   uuid NOT NULL REFERENCES tenants (id),
    name                        varchar(255) NOT NULL,
    email                       varchar(255),
    phone                       varchar(30),
    source                      varchar(20) NOT NULL,
    channel                     varchar(20),
    status                      varchar(20) NOT NULL DEFAULT 'NEW',
    responsible_user_id         uuid REFERENCES users (id),
    client_id                   uuid REFERENCES clients (id),
    property_id                 uuid REFERENCES properties (id),
    interest                    varchar(500),
    city                        varchar(255),
    state                       varchar(2),
    price_range_min             numeric(14, 2),
    price_range_max             numeric(14, 2),
    property_type_interest      varchar(20),
    bedrooms_interest           int,
    score                       int,
    loss_reason                 varchar(500),
    merged_into_id              uuid REFERENCES leads (id),
    last_contact_at             timestamptz,
    next_contact_at             timestamptz,
    created_at                  timestamptz NOT NULL DEFAULT now(),
    updated_at                  timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_leads_tenant_id ON leads (tenant_id);
CREATE INDEX idx_leads_status ON leads (tenant_id, status);
CREATE INDEX idx_leads_responsible ON leads (tenant_id, responsible_user_id);

CREATE TABLE tags (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   uuid NOT NULL REFERENCES tenants (id),
    name        varchar(100) NOT NULL,
    color       varchar(7) NOT NULL DEFAULT '#6b7280',
    created_at  timestamptz NOT NULL DEFAULT now(),
    UNIQUE (tenant_id, name)
);

CREATE TABLE lead_tags (
    lead_id uuid NOT NULL REFERENCES leads (id) ON DELETE CASCADE,
    tag_id  uuid NOT NULL REFERENCES tags (id) ON DELETE CASCADE,
    PRIMARY KEY (lead_id, tag_id)
);

CREATE TABLE lead_notes (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       uuid NOT NULL REFERENCES tenants (id),
    lead_id         uuid NOT NULL REFERENCES leads (id) ON DELETE CASCADE,
    author_user_id  uuid NOT NULL REFERENCES users (id),
    content         text NOT NULL,
    created_at      timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_lead_notes_lead_id ON lead_notes (lead_id);

CREATE TABLE lead_activities (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       uuid NOT NULL REFERENCES tenants (id),
    lead_id         uuid NOT NULL REFERENCES leads (id) ON DELETE CASCADE,
    type            varchar(30) NOT NULL,
    description     varchar(500) NOT NULL,
    actor_user_id   uuid REFERENCES users (id),
    created_at      timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_lead_activities_lead_id ON lead_activities (lead_id, created_at);

CREATE TABLE attachments (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id               uuid NOT NULL REFERENCES tenants (id),
    lead_id                 uuid REFERENCES leads (id) ON DELETE CASCADE,
    property_id             uuid REFERENCES properties (id) ON DELETE CASCADE,
    file_name               varchar(255) NOT NULL,
    content_type            varchar(255) NOT NULL,
    size_bytes              bigint NOT NULL,
    storage_path            varchar(1000) NOT NULL,
    media_type              varchar(20) NOT NULL DEFAULT 'DOCUMENT',
    position                int,
    uploaded_by_user_id     uuid NOT NULL REFERENCES users (id),
    created_at              timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_attachment_owner CHECK (lead_id IS NOT NULL OR property_id IS NOT NULL)
);
CREATE INDEX idx_attachments_lead_id ON attachments (lead_id);
CREATE INDEX idx_attachments_property_id ON attachments (property_id);

-- Row-Level Security

ALTER TABLE clients ENABLE ROW LEVEL SECURITY;
ALTER TABLE clients FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON clients
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);

ALTER TABLE properties ENABLE ROW LEVEL SECURITY;
ALTER TABLE properties FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON properties
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);

ALTER TABLE leads ENABLE ROW LEVEL SECURITY;
ALTER TABLE leads FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON leads
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);

ALTER TABLE tags ENABLE ROW LEVEL SECURITY;
ALTER TABLE tags FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON tags
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);

ALTER TABLE lead_notes ENABLE ROW LEVEL SECURITY;
ALTER TABLE lead_notes FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON lead_notes
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);

ALTER TABLE lead_activities ENABLE ROW LEVEL SECURITY;
ALTER TABLE lead_activities FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON lead_activities
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);

ALTER TABLE attachments ENABLE ROW LEVEL SECURITY;
ALTER TABLE attachments FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON attachments
    USING (tenant_id = current_setting('app.tenant_id', true)::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id', true)::uuid);

-- lead_tags não tem tenant_id próprio (é uma tabela de junção pura); a
-- política verifica o tenant através do lead ao qual a etiqueta pertence.
ALTER TABLE lead_tags ENABLE ROW LEVEL SECURITY;
ALTER TABLE lead_tags FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON lead_tags
    USING (EXISTS (
        SELECT 1 FROM leads l
        WHERE l.id = lead_tags.lead_id
        AND l.tenant_id = current_setting('app.tenant_id', true)::uuid
    ))
    WITH CHECK (EXISTS (
        SELECT 1 FROM leads l
        WHERE l.id = lead_tags.lead_id
        AND l.tenant_id = current_setting('app.tenant_id', true)::uuid
    ));
