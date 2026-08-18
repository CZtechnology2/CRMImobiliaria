# Roadmap de Implementação — CRM Imobiliário SaaS

> Mapa de fases para construção incremental. Cada fase é um marco entregável,
> testável e "demonstrável" antes de avançar para a próxima. Nada de pular fase.

Convenção: cada fase tem **Objetivo**, **Escopo técnico** (backend/frontend/infra)
e **Critério de pronto** (o que precisa estar funcionando para considerarmos concluída).

---

## Fase 0 — Fundação do Projeto
**Objetivo:** ter o esqueleto do monorepo rodando localmente via Docker, sem regra de negócio ainda.

- Estrutura de pastas (Clean Architecture) em `backend/` e `frontend/`
- `docker-compose.yml` com Postgres, Redis, RabbitMQ, backend, frontend, Nginx
- Backend: projeto Spring Boot 3 (Java 21) com Actuator + Swagger/OpenAPI básico subindo
- Frontend: Vite + React + TypeScript + Tailwind + Shadcn configurados, tela "Hello CRM"
- Flyway configurado com migration inicial vazia
- Lint/format (ESLint, Prettier, Checkstyle/Spotless), `.editorconfig`
- GitHub Actions: pipeline de build (backend + frontend) rodando em PR
- `README.md` de setup local

**Pronto quando:** `docker compose up` sobe tudo e front consegue chamar um endpoint `/health` do backend.

---

## Fase 1 — Multi-Tenant, Autenticação e RBAC
**Objetivo:** todo o sistema já nasce multi-tenant e seguro; nenhuma feature depois disso ignora tenant.

- Modelagem: `Tenant`, `User`, `Role`, `Permission`, estratégia de isolamento (schema-per-tenant vs. `tenant_id` em toda tabela + Hibernate Filter) — **decisão arquitetural crítica a validar com você antes de codar**
- Login/JWT + Refresh Token, logout, troca de senha
- Perfis: Admin Plataforma, Admin Imobiliária, Gerente, Coordenador, Corretor, Recepcionista, Assistente Comercial
- RBAC com permissões granulares por recurso/ação
- Middleware/interceptor que injeta `tenant_id` em toda query (garantia anti-vazamento)
- Cadastro de nova imobiliária (onboarding do tenant) + convite de usuários
- Frontend: telas de login, recuperação de senha, guarda de rotas por permissão

**Pronto quando:** dois tenants de teste, cada um só enxerga seus próprios usuários; matriz de permissões testada por perfil.

---

## Fase 2 — Domínio Core: Leads, Imóveis, Clientes
**Objetivo:** CRUD completo e normalizado das entidades centrais.

- Modelagem normalizada: Lead, Imóvel, Cliente, Etiqueta, Observação/Comentário, Anexo, Histórico/Timeline
- Campos de Lead: origem, status, responsável, canal, interesse, cidade/estado, faixa de preço, tipo, quartos, datas, motivo de perda, lead score (campo, sem IA ainda)
- Imóvel: fotos, vídeos, características, preço, condomínio, IPTU, localização, status (disponível/reservado/vendido/alugado)
- Mesclagem de leads duplicados
- Frontend: tabelas avançadas com filtros, busca, CRUD completo, upload de anexos/fotos

**Pronto quando:** um corretor consegue cadastrar lead, vincular imóvel/cliente, anexar documento e ver histórico completo.

---

## Fase 3 — Pipeline Kanban + Distribuição de Leads
**Objetivo:** leads fluem visualmente e são distribuídos automaticamente.

- Pipeline configurável por tenant (etapas customizáveis), drag-and-drop
- Motor de regras de distribuição: round robin, menor quantidade, maior conversão, cidade/bairro, plantão/disponibilidade, especialidade, origem, corretor favorito — regras ilimitadas e combináveis
- Distribuição manual, redistribuição, transferência
- Frontend: board Kanban performático (virtualização se necessário)

**Pronto quando:** lead novo entra e é automaticamente atribuído conforme regra ativa; cartão pode ser arrastado entre etapas.

---

## Fase 4 — Dashboard e Métricas
**Objetivo:** visão executiva ao entrar no sistema.

- Cards: leads hoje/semana, conversão, tempo médio de resposta, leads aguardando, corretores online/indisponíveis, total de imóveis, meta do mês
- Gráficos: origem, conversão, funil, performance de corretores, tempo de atendimento, ranking, mapa de calor
- Backend: endpoints agregados otimizados (evitar N+1, considerar materialized views/cache Redis)

**Pronto quando:** dashboard carrega em <1s com dados reais do tenant, responsivo, tema claro/escuro.

---

## Fase 5 — Captura Automática de Leads
**Objetivo:** leads chegam sozinhos de múltiplas fontes.

- Webhooks genéricos + endpoints dedicados (Facebook Lead Ads, Google Ads, landing pages, site, portais — Zap, Viva Real, OLX)
- Importação CSV/Excel com mapeamento de colunas
- Fila (RabbitMQ) para processar ingestão sem travar o request
- Deduplicação na entrada

**Pronto quando:** um webhook de teste cria lead automaticamente, cai na fila de distribuição da Fase 3.

---

## Fase 6 — Atendimento (Chat interno, Agenda, Follow-up)
**Objetivo:** ferramentas de trabalho diário do corretor.

- Chat interno entre equipe, registro de ligações/visitas/propostas
- Agenda com integração Google Calendar/Outlook, lembretes, tarefas, checklist
- Follow-up e alertas de próximo contato

**Pronto quando:** corretor agenda visita, recebe lembrete, registra resultado, tudo refletido na timeline do lead.

---

## Fase 7 — Integração WhatsApp (Evolution API)
**Objetivo:** comunicação nativa via WhatsApp dentro do CRM.

- Conexão com Evolution API, múltiplos números por tenant
- Envio/recebimento de mensagens, templates, mensagens rápidas, resposta automática básica
- Disparo individual e em massa (com limites anti-ban)
- Chat integrado na tela do lead + transferência de conversa

**Pronto quando:** conversa completa de WhatsApp aparece na timeline do lead, corretor responde pelo CRM.

---

## Fase 8 — Notificações em Tempo Real
**Objetivo:** ninguém perde lead por falta de aviso.

- WebSocket (STOMP) para eventos: novo lead, mensagem recebida, mudança de pipeline
- Notificações push, e-mail, WhatsApp
- Painel de "corretores online" em tempo real (liga com card do dashboard)

**Pronto quando:** evento no backend aparece instantaneamente no frontend sem refresh.

---

## Fase 9 — Inteligência Artificial
**Objetivo:** diferencial competitivo do produto.

- Integração com OpenAI/LLM (camada abstrata para trocar provedor)
- Qualificação automática de lead + cálculo de lead score/chance de venda
- Sugestão do melhor corretor para o lead (complementa motor de distribuição)
- Sugestão de imóveis compatíveis
- Geração de mensagens, resumo de conversa, resumo diário/semanal
- Análise de sentimento, detecção de urgência, criação automática de tarefas

**Pronto quando:** lead novo recebe score e sugestão de corretor/imóveis automaticamente; resumo diário é gerado.

---

## Fase 10 — Automações Visuais (estilo n8n)
**Objetivo:** usuário monta fluxos sem código.

- Editor visual de fluxo (gatilho → condição → ação)
- Gatilhos: lead criado/atualizado/perdido, nova mensagem, visita marcada, venda realizada
- Ações: WhatsApp, e-mail, criar tarefa, mover pipeline, trocar responsável, etiqueta, webhook, executar IA, esperar tempo
- Motor de execução assíncrono (RabbitMQ) com log de execução

**Pronto quando:** um fluxo criado na UI executa de ponta a ponta e fica auditável.

---

## Fase 11 — Relatórios e Exportação
**Objetivo:** dados para gestão e diretoria.

- Relatórios: conversão, tempo de atendimento, vendas, origens, campanhas, ROI, performance, funil, perdas
- Exportação Excel/CSV/PDF

**Pronto quando:** gerente exporta relatório mensal completo em 3 formatos.

---

## Fase 12 — Financeiro, Metas e Gamificação
**Objetivo:** módulos de gestão de negócio e engajamento de equipe.

- Controle de comissões por venda/corretor
- Metas do mês, ranking, gamificação

**Pronto quando:** venda fechada gera comissão calculada e reflete no ranking.

---

## Fase 13 — Documentos e Assinatura Digital
**Objetivo:** fechar o ciclo de venda dentro do CRM.

- Gestão de documentos do cliente/contrato
- Integração com provedor de assinatura digital

**Pronto quando:** contrato é gerado, enviado para assinatura e status atualizado automaticamente.

---

## Fase 14 — API Pública / Webhooks / SDK
**Objetivo:** CRM se integra com ERPs e portais externos.

- API pública versionada, documentada (Swagger), autenticação por API Key/OAuth
- Webhooks de saída configuráveis por tenant
- Rate limiting

**Pronto quando:** parceiro externo consegue criar lead e consultar status via API pública documentada.

---

## Fase 15 — PWA e Polimento de Frontend
**Objetivo:** uso mobile de verdade.

- PWA instalável, offline básico, push notifications
- Revisão de responsividade, tema claro/escuro, performance (lazy loading, code splitting)

**Pronto quando:** app instala no celular e funciona como app nativo para o essencial (leads, chat, agenda).

---

## Fase 16 — Segurança Avançada e Compliance
**Objetivo:** produto pronto para vender com confiança.

- 2FA, criptografia de dados sensíveis, rate limiting global, auditoria completa (logs de quem fez o quê)
- Conformidade LGPD (consentimento, exclusão de dados, exportação de dados do titular)
- Rotina de backup e teste de restore

**Pronto quando:** checklist de segurança revisado (idealmente com `/security-review`).

---

## Fase 17 — Qualidade, Testes e Deploy Produção
**Objetivo:** confiabilidade para operar em produção com múltiplos clientes.

- Cobertura de testes unitários/integração ≥ 80% (backend e frontend)
- CI/CD completo (build, test, lint, deploy) via GitHub Actions
- Nginx + Docker Compose de produção, scripts de deploy para VPS
- Testes de carga (preparar para milhares de usuários simultâneos)

**Pronto quando:** pipeline de CI/CD faz deploy automático em produção após merge na main, com testes passando.

---

## Como vamos trabalhar
Uma fase por vez. Em cada fase eu vou propor a modelagem/design antes de escrever código
quando houver decisão arquitetural relevante (ex: multi-tenant strategy na Fase 1),
e você aprova ou ajusta antes de eu implementar.

**Próximo passo sugerido:** Fase 0 (Fundação do Projeto).
