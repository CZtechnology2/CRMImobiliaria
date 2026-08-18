-- Fase 8: notificações em tempo real (WebSocket/STOMP) + canal de e-mail.
-- Presença online é rastreada em memória (não precisa de tabela — ver
-- PresenceRegistry); a única mudança de schema é o opt-out de e-mail por
-- usuário, para não espamar quem prefere só o alerta em-app/push.
ALTER TABLE users ADD COLUMN email_notifications_enabled boolean NOT NULL DEFAULT true;
