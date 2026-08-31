#!/bin/bash
# Cria o role restrito que a APLICAÇÃO usa em runtime (spring.datasource).
#
# Por quê: a imagem oficial do Postgres cria POSTGRES_USER (crm_user) como
# SUPERUSER, e superuser ignora RLS FORCE e ignora REVOKE. Enquanto a aplicação
# conectasse como crm_user, o isolamento multi-tenant (RLS das migrations) e a
# imutabilidade da trilha de auditoria (audit_log: só INSERT+SELECT) seriam
# ambos inócuos.
#
# Divisão de papéis (mesmo modelo do api_audit_log do DeskcommCRM, onde a app
# nunca é dona da tabela):
#   crm_user  -> SUPERUSER, dono das tabelas, roda o Flyway (spring.flyway.*)
#   crm_app   -> NOSUPERUSER NOBYPASSRLS, sem DDL, usado por spring.datasource
#
# Este script só roda na PRIMEIRA inicialização do volume (postgres_data vazio).
# Em dev, recriar com `docker compose down -v`. No CI, um passo psql equivalente
# roda no workflow (GitHub Actions services: não monta arquivos). Os GRANTs em
# tabelas concretas ficam na migration V17 (versionada, roda em todo ambiente).
set -euo pipefail

APP_USER="${DB_APP_USER:-crm_app}"
APP_PASSWORD="${DB_APP_PASSWORD:-crm_app_password}"

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<-SQL
	DO \$\$
	BEGIN
	    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = '${APP_USER}') THEN
	        CREATE ROLE ${APP_USER} LOGIN PASSWORD '${APP_PASSWORD}'
	            NOSUPERUSER NOBYPASSRLS NOCREATEDB NOCREATEROLE;
	    END IF;
	END
	\$\$;

	-- Acesso ao schema; os privilégios por tabela vêm da migration V17.
	GRANT USAGE ON SCHEMA public TO ${APP_USER};
SQL
