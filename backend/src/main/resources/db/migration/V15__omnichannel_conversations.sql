-- Generaliza o schema de mensageria: WhatsApp deixa de ser o único canal
-- suportado, abrindo caminho para Instagram/Messenger (Meta Graph API) sob o
-- mesmo modelo de conversa/mensagem. Rename em vez de tabelas paralelas —
-- banco só de dev, sem dado de produção a preservar (mesmo raciocínio já
-- usado na V10 ao trocar evolution_* por provider_*).
--
-- whatsapp_templates, whatsapp_auto_reply_rules, whatsapp_bulk_campaigns e
-- whatsapp_bulk_recipients permanecem como estão: são funcionalidades
-- exclusivas do WhatsApp (a API de envio da Meta tem janela de 24h e política
-- anti-spam mais restrita, que tornam disparo em massa nos moldes atuais
-- inviável para Instagram/Messenger) e continuam referenciando
-- channel_instances pelo mesmo instance_id (o rename da tabela referenciada
-- não quebra a FK, que segue o OID, não o nome).
--
-- Nomes de índices/constraints antigos (ex.: idx_whatsapp_conversations_*)
-- não são renomeados aqui — continuam funcionando normalmente após o rename
-- da tabela, só ficam com o nome "antigo" por uma questão estética.

ALTER TABLE whatsapp_instances RENAME TO channel_instances;
ALTER TABLE channel_instances RENAME COLUMN phone_number TO external_account_id;
ALTER TABLE channel_instances ADD COLUMN channel varchar(20) NOT NULL DEFAULT 'WHATSAPP';
ALTER TABLE channel_instances ALTER COLUMN channel DROP DEFAULT;
-- Credenciais específicas da Meta (Instagram/Messenger) — nulas para instâncias WhatsApp.
-- provider_token é reaproveitado como o Page Access Token quando o canal é Meta.
ALTER TABLE channel_instances ADD COLUMN meta_page_id varchar(50);
ALTER TABLE channel_instances ADD COLUMN meta_ig_business_account_id varchar(50);

ALTER TABLE whatsapp_conversations RENAME TO conversations;
ALTER TABLE conversations RENAME COLUMN contact_phone TO contact_identifier;
ALTER TABLE conversations ALTER COLUMN contact_identifier TYPE varchar(200);
ALTER TABLE conversations ADD COLUMN channel varchar(20) NOT NULL DEFAULT 'WHATSAPP';
ALTER TABLE conversations ALTER COLUMN channel DROP DEFAULT;

ALTER TABLE whatsapp_messages RENAME TO conversation_messages;
