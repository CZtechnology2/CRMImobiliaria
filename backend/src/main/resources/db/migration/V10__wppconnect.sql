-- Troca da Evolution API pelo WPPConnect como provedor de WhatsApp
-- (instabilidade recorrente da Evolution API motivou a troca). Colunas deixam
-- de referenciar o provedor específico ("evolution_*") e passam a ser
-- provider-neutras, para não exigir outra migration de rename se o provedor
-- mudar de novo no futuro. `provider_token` é novo: diferente da Evolution
-- (uma chave global para tudo), o WPPConnect autentica cada chamada com um
-- Bearer token específico da sessão, obtido uma vez via generate-token e
-- persistido aqui.
ALTER TABLE whatsapp_instances RENAME COLUMN evolution_instance_name TO provider_instance_name;
ALTER TABLE whatsapp_instances ADD COLUMN provider_token text;
ALTER TABLE whatsapp_messages RENAME COLUMN evolution_message_id TO provider_message_id;
