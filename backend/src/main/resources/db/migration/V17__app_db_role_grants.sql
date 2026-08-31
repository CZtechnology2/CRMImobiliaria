-- Concede à role de aplicação (${app_db_user}) os privilégios de runtime sobre
-- o schema já migrado, e configura os privilégios padrão para as tabelas que
-- as próximas migrations criarem.
--
-- Contexto: a partir daqui a aplicação conecta como ${app_db_user}
-- (NOSUPERUSER NOBYPASSRLS), não mais como o dono/superuser crm_user — que
-- passa a ser exclusivamente o usuário do Flyway (spring.flyway.user). Sem
-- isso, RLS FORCE e os REVOKEs de audit_log seriam ignorados (superuser).
-- Ver docker/postgres/initdb/01-app-role.sh e docs/PLAN-auditoria.md §1.0.
--
-- A role é criada fora do Flyway (init script do Postgres em dev/prod; passo
-- psql no CI) porque o pool principal do Spring precisa autenticar com ela
-- antes de qualquer migration rodar. Esta migration cuida só dos GRANTs, que
-- são idempotentes e podem rodar como crm_user.

-- DML em tudo que já existe. A migration de audit_log fará o próprio REVOKE
-- de UPDATE/DELETE depois, sobrescrevendo o grant amplo abaixo para aquela
-- tabela. (V16 está reservada para a PR de opt-out do WhatsApp, ainda não
-- mergeada em dev; por isso estas migrations começam em V17.)
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO ${app_db_user};
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO ${app_db_user};

-- Tabelas/sequences criadas por crm_user daqui pra frente já nascem acessíveis
-- à aplicação, sem precisar de um GRANT manual em cada migration nova.
ALTER DEFAULT PRIVILEGES FOR ROLE crm_user IN SCHEMA public
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO ${app_db_user};
ALTER DEFAULT PRIVILEGES FOR ROLE crm_user IN SCHEMA public
    GRANT USAGE, SELECT ON SEQUENCES TO ${app_db_user};
