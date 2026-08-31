# Plano — Trilha de Auditoria Imutável (`audit_log`)

Fase 16 (Segurança Avançada e Compliance). Objetivo: uma única trilha imutável
"quem fez o quê", correlacionada por `X-Request-Id`, cobrindo toda mutação nas
entidades sensíveis. Pré-requisito para investigação de incidente/fraude e
primeiro item pedido por comprador enterprise.

Referência: **DeskcommCRM** `api_audit_log`. Decisão do dono do projeto
(2026-08-30): fazer "do jeito melhor e mais parecido com o DeskcommCRM".
Isso fixa as escolhas abaixo — **Caminho B** (role de app não-superuser).

### Modelo DeskcommCRM (lido de `supabase/baseline.sql` + migration 0167)

| Aspecto | Como o DeskcommCRM faz | Como replicamos aqui |
|---|---|---|
| Imutabilidade | **Sem GRANT de UPDATE/DELETE a nenhum role** de app (`authenticated`/`service_role`/`anon`). App nunca é dono da tabela. Sem trigger. | `crm_app` não-superuser, não-dono. `GRANT SELECT, INSERT` só. `crm_user` (dono/migrator) segue superuser mas a app não usa ele. |
| RLS | `ENABLE` (app não é dono). Policy **separada** de INSERT e de SELECT. Zero policy de UPDATE/DELETE. | `ENABLE` + `FORCE` (aqui o dono roda migrations; FORCE por consistência). INSERT policy + SELECT policy. |
| SELECT policy | platform admin OU (membro da org E papel ≥ admin) | PLATFORM_ADMIN OU (`tenant_id` do ator E `AUDIT_VIEW`) |
| Retenção | `fn_expurgar_auditoria_vencida()` **SECURITY DEFINER**, DELETE em lote, **piso de 90 dias dentro da função**, `EXECUTE` só p/ `service_role`, chamada por cron. **Não particiona.** Default 1825 dias (5 anos). Função loga o próprio expurgo. | `fn_expurgar_auditoria_vencida(p_retencao_dias, p_limite)` SECURITY DEFINER (dono = `crm_user`), piso 90d, `EXECUTE` só `crm_app`, chamada por `AuditRetentionJob`. Default configurável (`app.audit.retention-months`, 24 → 60 p/ alinhar? decidir). |
| Writer | `audit()` **fire-and-forget**, falha NUNCA bloqueia a mutação, erro barulhento (console.error + Sentry). | Ver §4 — adaptado: mesma doutrina fire-and-forget, mas via `TransactionSynchronization` afterCommit OU `@Async` REQUIRES_NEW, com log WARN alto. |
| Vocabulário | `AUDIT_ACTIONS` = **um array canônico**, códigos com namespace pontilhado (`lead.created`, `auth.login_failed`). Tipo derivado do array. Filtro do painel derivado do MESMO array (sem sync manual). Append no fim, nunca renomeia. | `AuditAction` enum Java, códigos `RECURSO_VERBO` ou string pontilhada. Endpoint expõe a lista p/ o filtro do frontend (sem cópia manual). |
| Colunas extras | `acting_as_platform_admin bool`, `bypassed_rls bool`, `actor_ip inet`, `actor_user_agent text`, `metadata jsonb` (sem before/after) | Manter lista do escopo (`before`/`after jsonb` + `summary`), somar `acting_as_platform_admin`. `ip inet`, `user_agent text`. |
| PII em falha de login | `hashEmail()` = sha256 do e-mail normalizado (correlaciona sem PII plaintext) | idem util |

**Diferença deliberada mantida**: o escopo aqui pede `before`/`after` com diff
por campo — DeskcommCRM só tem `metadata`. Mantemos `before`/`after jsonb`.

**Diferença forçada pelo stack**: retenção — DeskcommCRM faz DELETE em lote via
SECURITY DEFINER. Aqui **seguimos igual** (não particionar), porque a função
definer resolve o "quem tem dono não sai" sem segundo role nem flag de bypass,
e é o padrão do DeskcommCRM.

---

## 0. Checagens que travam o design (fazer ANTES da migration)

> **RESULTADO (2026-08-30, testado no container `pgvector/pgvector:pg16` do compose):**
>
> ```
> SELECT rolname, rolsuper, rolbypassrls FROM pg_roles WHERE rolname = current_user;
>  crm_user | rolsuper = t | rolbypassrls = t
> ```
>
> - **§0.1 CONFIRMADO**: `crm_user` é **superuser E bypassrls**. `REVOKE UPDATE,DELETE`
>   é ignorado; RLS `FORCE` das migrations V2/V6/V14 **não está sendo aplicada hoje**
>   em dev/CI (isolamento entre tenants depende só do filtro da aplicação).
>   Teste (A): `REVOKE UPDATE,DELETE ON _rt FROM crm_user` → `UPDATE`/`DELETE`
>   ainda funcionam.
> - **§0.2 CONFIRMADO**: role dono **não-superuser** (`crm_app`, `NOSUPERUSER
>   NOBYPASSRLS`) **respeita** `REVOKE` → `UPDATE _rt` retorna
>   `ERROR: permission denied for table _rt`. **Sem trigger de imutabilidade.**
>
> **Conclusão**: introduzir role de aplicação não-superuser é pré-requisito
> obrigatório (§1.0). Sem isso nenhum critério de imutabilidade/RLS tem valor.
> Correção também beneficia o isolamento multi-tenant já existente.

> **BLAST RADIUS de mover app p/ `crm_app` NOBYPASSRLS (testado 2026-08-30):**
> Só V2 tem o escape `NULLIF(...) IS NULL OR`. V3/V4/V5/V6/V7/V8/V11/V13/V14/V16
> usam a forma estrita. Com `set_config('app.tenant_id','')` (o que o
> `TenantAwareDataSource` faz quando não há tenant):
> `SELECT ... FROM leads` → `ERROR: invalid input syntax for type uuid: ""`.
> Caminhos que rodam SEM tenant e batem em tabela estrita:
> - `WhatsAppWebhookService:90` `findByWebhookToken` (channel_instances V8) **ANTES** do `TenantContext.set`
> - `MetaWebhookService:118` `findByMetaIgBusinessAccountId` idem
> - `login` / `register-tenant` / `refresh` → OK (só tocam users/refresh_tokens, V2 tem escape; seed de pipeline roda com tenant já setado)
> - `PlatformTenantService` → OK (só `tenants`, sem RLS)
>
> Ou seja: mover a app pra `crm_app` **quebra a ingestão via webhook** até
> normalizar as policies. Isso torna a §1.0 uma mudança grande (nova migration
> normalizando ~10 migrations OU corrigir os fluxos webhook).

> **DECISÃO (dono do projeto, 2026-08-30): Caminho B** — role de app
> não-superuser, igual ao modelo DeskcommCRM.
>
> **EXECUTADO (PR1, branch `feature/auditoria-db-app-role`):**
> - `docker/postgres/initdb/01-app-role.sh` cria `crm_app` (NOSUPERUSER
>   NOBYPASSRLS) na 1ª subida do volume; passo `psql` equivalente no CI.
> - `application.yml`: `spring.datasource` → `crm_app`; `spring.flyway.user`
>   → `crm_user` (datasource separado, não passa pelo TenantAwareDataSource).
> - `DB_APP_USER`/`DB_APP_PASSWORD` em compose dev+prod + `.env.example`.
> - `V17__app_db_role_grants.sql`: GRANT DML em tudo + `ALTER DEFAULT
>   PRIVILEGES FOR ROLE crm_user` (placeholder `${app_db_user}`).
> - `V18__rls_auth_tenant_escape_fix.sql`: **conserta bug latente da V2** —
>   o escape `... OR tenant_id = current_setting('app.tenant_id',true)::uuid`
>   estoura `invalid input syntax for type uuid: ""` dentro de política RLS
>   (o planejador constant-folda o cast antes do short-circuit do OR). Nunca
>   apareceu porque a app era superuser+bypassrls. Fix: `NULLIF(...,'')::uuid`
>   na 2ª cláusula. Só `users` + `refresh_tokens` (as únicas que a app toca
>   sem tenant). V3+ ficam **estritas de propósito** (500 barulhento >
>   vazamento silencioso).
>
> **Numeração**: durante o PR1 o `origin/dev` foi force-pushed
> `58540ec → 76e3496` (o commit de opt-out do WhatsApp voltou pra
> `feature/whatsapp-opt-out`, vai entrar por PR). A branch foi rebaseada em
> `origin/dev`. **V16 fica reservada** para o opt-out; minhas migrations são
> **V17/V18** (Flyway tolera o gap V15→V17 num DB novo). Migration de
> auditoria = **V19**.
>
> **Resultado dos testes como `crm_app`**:
> - 1ª rodada: 53/59 falhas, todas em `registerTenant` (bug da V2 → V18).
> - 2ª rodada (pós-V18): 20 falhas. Duas causas raiz:
>   1. **Fluxos públicos sem `TenantContext`** — `LeadIngestionService`
>      (webhook ingest) e `AppointmentService.exportIcsForCalendarToken`
>      (feed .ics) resolvem o tenant de um token mas não o põem no contexto
>      antes de tocar tabela RLS. Fix: `TenantContext.set(...)` nesses pontos
>      (limpeza fica com `JwtAuthenticationFilter`, que roda em rota pública).
>   2. **`TenantContext.clear()` dentro de método `@Transactional`** —
>      `WhatsAppWebhookService.handleWebhook` e `MetaWebhookService.handleEvent`
>      limpam o contexto num `finally` ANTES do commit. O Hibernate só faz
>      flush dos INSERTs no commit → `set_config('app.tenant_id','')` já
>      rodou → RLS barra (`""::uuid`). Nunca apareceu (app era superuser).
>      Fix: remover o `clear()` (WhatsApp) / `clear()` + `entityManager.flush()`
>      por entry (Meta — array `entry` pode agrupar tenants). Auditado
>      `grep TenantContext.clear()`: os 4 jobs e os 8 listeners RabbitMQ estão
>      corretos (clear após o commit do processor, método externo não-tx).
> - **Baseline** (app como `crm_user` superuser): **5 falhas pré-existentes,
>   não relacionadas** — 4 timeouts de IA (sem `OPENAI_API_KEY` no `.env`:
>   `AiFlowTest` x2, `ConversationAgentFlowTest` x2) + `WhatsAppFlowTest
>   .templateComPlaceholder...:173`. Alvo do `crm_app`: bater essas 5, não
>   menos falhas totais.
> - 3ª rodada (pós-fixes de código): 6 falhas = 5 do baseline + 1 nova:
>   `ConversationAgentFlowTest.countEmbeddingRows` (helper de teste) fazia
>   `SELECT tenant_id FROM clients` (RLS) sem contexto — ovo-e-galinha. Fix:
>   helper recebe o tenantId decodificado do JWT do teste.
> - 4ª rodada (pós-fix do helper): [rodando] — alvo: 5 = baseline exato.

### 0.1 `crm_user` é superuser? (bloqueia TUDO)

A imagem oficial do Postgres cria `POSTGRES_USER` como **superuser**
(`docker-compose.yml:12`). Superuser **ignora RLS `FORCE` e ignora `REVOKE`**.
Se confirmado, todo o isolamento multi-tenant atual (V2/V6/V14) também está
silenciosamente furado em dev/prod — e o critério "UPDATE/DELETE falha" passa
como falso-positivo.

```sql
SELECT rolsuper, rolbypassrls FROM pg_roles WHERE rolname = 'crm_user';
```

- Se `rolsuper = true` → **item de plano** (§1.0): provisionar um role de
  aplicação dedicado, não-superuser, dono das tabelas (ou dono = migrator e
  app = role restrito). Ajustar `docker/` + compose + CI.
- Se já não-superuser → seguir.

### 0.2 `REVOKE` no dono funciona?

Dono **não** ignora GRANT/REVOKE (só ignora RLS — por isso V2 usa `FORCE`).
Revogar de um dono não-superuser tem efeito; ele pode re-`GRANT` (é dono), mas
um `UPDATE` cru retorna `permission denied`. Confirmar:

```sql
-- como crm_user, após criar a tabela
REVOKE UPDATE, DELETE ON audit_log FROM crm_user;
UPDATE audit_log SET summary = 'x';   -- esperado: ERROR permission denied
DELETE FROM audit_log;                -- esperado: ERROR permission denied
```

Se funcionar: **não precisamos de trigger de imutabilidade.** REVOKE + PK sem
`updated_at` + retenção por partição (§7) é suficiente e mais simples.

### 0.3 Métodos de mutação reais (LEVANTADO 2026-08-30)

Escopo desta fase (entidades sensíveis do critério):

| Método | Arquivo:linha |
|---|---|
| `LeadService.createLead` | `application/lead/LeadService.java:112` |
| `LeadService.updateLead` | `:155` |
| `LeadService.deleteLead` | `:190` |
| `LeadService.moveToStage` | `:263` |
| `LeadService.assignAgent` | `:297` |
| `LeadService.addTag` / `removeTag` | `:211` / `:221` (avaliar — talvez timeline só) |
| `UserService.createUser` / `updateUser` / `deleteUser` | `application/user/UserService.java:35/56/73` |
| `DistributionRuleService.create` / `update` / `delete` | `application/pipeline/DistributionRuleService.java:38/47/55` |
| `PipelineStageService.create` / `update` / `delete` | `application/pipeline/PipelineStageService.java:35/48/77` |
| `WhatsAppBulkCampaignService.createCampaign` | `application/whatsapp/WhatsAppBulkCampaignService.java:63` |
| `WhatsAppInstanceService.connectInstance` / `disconnectInstance` / `setAiAgentEnabled` | `application/whatsapp/WhatsAppInstanceService.java:52/126/118` |
| `MetaInstanceService.connectInstance` / `disconnectInstance` / `setAiAgentEnabled` | `application/meta/MetaInstanceService.java:46/83/75` |
| `ConversationService.sendMessage` (handoff IA→humano) | `application/conversation/ConversationService.java:61` (seta `handedOffAt` :111) |
| `AutomationFlowService.create/update/delete/activate/deactivate` | `application/automation/AutomationFlowService.java:44/53/62/67/76` |
| `LeadIngestionProcessor.createLeadFromMessage` (ator `WEBHOOK`) | `application/ingestion/LeadIngestionProcessor.java:69` |

**Toggle IA** = `setAiAgentEnabled` (WhatsApp + Meta) + `ConversationService`
handoff. Não existe um `ConversationAgentService` — o estado vive em
`ChannelInstance.aiAgentEnabled` e em `Conversation.handedOffAt`.

Fora de escopo desta fase (ficam só no timeline / logs próprios): notas,
anexos, tarefas, clientes, imóveis, chat interno, appointments. Reavaliar
depois.

---

## 1. Banco — migration `V19__audit_log.sql`

### 1.0 (condicional) Role de aplicação

Se §0.1 mostrar superuser: criar `crm_app` não-superuser, `NOBYPASSRLS`, e
mover a aplicação para ele; `crm_user` (ou um `crm_migrator`) permanece dono
para Flyway. Documentar no compose/CI. Isso é escopo mínimo para o critério de
imutabilidade ter valor — sem isso nada abaixo é garantia.

### 1.1 Tabela (particionada por mês)

```sql
CREATE TABLE audit_log (
    id            uuid        NOT NULL DEFAULT gen_random_uuid(),
    tenant_id     uuid        NOT NULL REFERENCES tenants (id),
    actor_user_id uuid        REFERENCES users (id),        -- NULL p/ ator sistema
    actor_role    varchar(30) NOT NULL,                      -- Role enum + SYSTEM/AUTOMATION/WEBHOOK
    action        varchar(50) NOT NULL,                      -- AuditAction enum
    resource_type varchar(40) NOT NULL,
    resource_id   uuid,
    summary       varchar(500) NOT NULL,
    before        jsonb,
    after         jsonb,
    request_id    varchar(64),                               -- text, NÃO uuid (client-controlled)
    ip            varchar(64),
    user_agent    varchar(400),
    created_at    timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (id, created_at)                              -- PK precisa conter a chave de partição
) PARTITION BY RANGE (created_at);
```

- **Sem** coluna/índice de update. Sem `updated_at`.
- `PARTITION BY RANGE (created_at)` — não por causa de trigger, mas porque
  `DETACH`/`DROP` de partição é direito de **dono**, não afetado por
  `REVOKE DELETE`. Um único role serve imutabilidade **e** expurgo, sem
  segundo DataSource e sem flag de bypass.
- Criar partições `audit_log_YYYYMM` para mês corrente + próximos 2. Uma
  `audit_log_default` como rede de segurança.

### 1.2 Imutabilidade

```sql
REVOKE UPDATE, DELETE, TRUNCATE ON audit_log FROM PUBLIC;
REVOKE UPDATE, DELETE, TRUNCATE ON audit_log FROM crm_user;  -- ou crm_app
GRANT INSERT, SELECT ON audit_log TO crm_user;               -- ou crm_app
```

Aplicar o mesmo REVOKE/GRANT em cada partição nova (a partição herda a
estrutura mas o job de retenção precisa reafirmar em partições que ele cria —
ver §7). **Rejeitado:** trigger `BEFORE UPDATE/DELETE` com flag de bypass
(`current_setting('app.audit_bypass')`) — qualquer código pode setar a flag,
o que anula a garantia. Se não formos particionar, o fallback é um segundo
role com `DELETE`-only só nessa tabela para o job — não um bypass.

### 1.3 RLS

```sql
ALTER TABLE audit_log ENABLE ROW LEVEL SECURITY;
ALTER TABLE audit_log FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON audit_log
    USING (
        NULLIF(current_setting('app.tenant_id', true), '') IS NULL
        OR tenant_id = current_setting('app.tenant_id', true)::uuid
    )
    WITH CHECK (
        NULLIF(current_setting('app.tenant_id', true), '') IS NULL
        OR tenant_id = current_setting('app.tenant_id', true)::uuid
    );
```

**Usar a forma V2 (com `NULLIF ... IS NULL OR`), não a forma estrita V6/V14.**
Motivo concreto: `PLATFORM_ADMIN` tem `tenant_id = NULL` → `TenantContext` null
→ `app.tenant_id = ''` → a forma estrita faz `''::uuid` → `ERROR: invalid input
syntax for type uuid` (não "zero linhas"). A tela serve "admin da plataforma"
também, então o escape vazio é obrigatório; a autorização real do endpoint de
plataforma fica no `@PreAuthorize`.

`WITH CHECK` idem: o INSERT precisa passar. Confirmar que todo caminho que
audita tem `TenantContext` setado (JWT filter ✓, `LeadIngestionListener` ✓,
jobs ✓ — mas o `AuditService` deve setar explicitamente `tenant_id` no insert
a partir do contexto, nunca confiar só na policy).

### 1.4 Índices (orçamento < 1s)

```sql
CREATE INDEX idx_audit_log_tenant_created   ON audit_log (tenant_id, created_at DESC);
CREATE INDEX idx_audit_log_actor            ON audit_log (tenant_id, actor_user_id, created_at DESC);
CREATE INDEX idx_audit_log_resource         ON audit_log (tenant_id, resource_type, resource_id, created_at DESC);
CREATE INDEX idx_audit_log_action           ON audit_log (tenant_id, action, created_at DESC);
CREATE INDEX idx_audit_log_request          ON audit_log (tenant_id, request_id);
```

Partition pruning por `created_at` ajuda quando há filtro de período.

---

## 2. `X-Request-Id` — filtro + propagação

### 2.1 `RequestIdFilter extends OncePerRequestFilter`

- Ordenar **antes** de `JwtAuthenticationFilter` (`@Order` /
  `addFilterBefore`).
- Ler header `X-Request-Id`. **Sanitizar**: cortar em 64 chars, remover
  `\r`/`\n` (senão vira log injection via MDC), aceitar só
  `[A-Za-z0-9._-]`. Se ausente/inválido → gerar `UUID.randomUUID()`.
- `MDC.put("requestId", id)` + guardar em `RequestContext` (ThreadLocal
  próprio, análogo a `TenantContext`) para o `AuditService` ler sem depender
  de `HttpServletRequest`.
- Também capturar `ip` (respeitar `X-Forwarded-For` se atrás de proxy —
  nginx no `docker/`) e `User-Agent` no `RequestContext`.
- `response.setHeader("X-Request-Id", id)` — fechar o loop pro frontend.
- `finally`: `MDC.remove` + `RequestContext.clear()`.

### 2.2 Logs

Sem `logback-spring.xml` hoje (default do Boot). Adicionar em
`application.yml`:

```yaml
logging:
  pattern:
    level: "%5p [%X{requestId:-}]"
```

(ou criar `logback-spring.xml` se quiser mais controle).

### 2.3 Contextos sem HTTP

- **RabbitMQ**: propagar `requestId` no header da mensagem. `RabbitMQConfig` —
  no publisher (`LeadIngestionPublisher`, `AutomationTriggerPublisher`,
  `LeadAiInsightPublisher`) setar `message.getMessageProperties().setHeader
  ("X-Request-Id", RequestContext.get())`; no `@RabbitListener` ler o header e
  popular `RequestContext`/MDC no início, limpar no `finally` (mesmo padrão do
  `TenantContext` já existente ali).
- **Jobs `@Scheduled`**: gerar um `requestId` novo por execução (prefixo
  `job:` opcional) e setar no `RequestContext`.

### 2.4 Frontend

`frontend/src/services/api.ts` — interceptor de request no axios que gera um
`crypto.randomUUID()` por chamada e envia `X-Request-Id`. Assim o id na tela
de auditoria bate com o id que o usuário/suporte vê no browser.

---

## 3. Camada de auditoria — chamadas explícitas (não AOP)

**Decisão: `auditService.record(...)` explícito nos pontos de mutação.**
Justificativa: AOP sobre `repository.save(lead)` não distingue "mudança de
etapa" de "reatribuição" — ambos são o mesmo `save`. `LeadService.updateLead`
**já computa** `previousStatus` / `previousResponsible` / `previousClient` /
`previousProperty` — o diff já existe no código. As chamadas de auditoria
ficam **ao lado das chamadas `logActivity(...)` existentes** (que continuam
separadas — ver §8).

### 3.1 API

```java
auditService.record(
    AuditAction.LEAD_STAGE_CHANGED,
    "lead", leadId,
    before,          // Object/Map ou null
    after,           // Object/Map ou null
    "Etapa alterada de X para Y"   // summary humano
);
```

`AuditService`:
1. Lê ator de `SecurityContextHolder` (`AuthenticatedUser`) → `actor_user_id`,
   `actor_role`. Se ausente → resolve ator sistema (§3.3).
2. Lê `request_id` / `ip` / `user_agent` de `RequestContext`.
3. Lê `tenant_id` de `TenantContext` (obrigatório; se null e ator não-plataforma
   → log WARN e aborta o registro sem quebrar o negócio).
4. Constrói `before`/`after` via `DiffCalculator` (§5).
5. `auditLogRepository.save(entity)` — **na mesma transação** do negócio.

### 3.2 Transação (fail-safe vs fail-closed)

- **Construção do payload** (diff, serialização JSON): `try/catch` amplo,
  degrada para payload mínimo (`{"_error":"diff_failed"}`). O insert em si é
  quase infalível.
- **A linha**: dentro da transação do negócio. Se o negócio faz rollback, a
  linha de auditoria some junto — **correto**, porque nenhuma mutação
  aconteceu. Isso torna "toda mutação gera 1 linha" provável e testável.
- Não usar `@Async` nem `REQUIRES_NEW`.

### 3.3 Atores de sistema

`actor_user_id` nullable. `actor_role` aceita, além do `Role` enum:
`SYSTEM` (jobs), `AUTOMATION` (motor de automações), `WEBHOOK` (ingestão
pública). `AuditService` resolve nesta ordem: `AuthenticatedUser` no
SecurityContext → senão um `actor` explícito passado pelo caller → senão
`SYSTEM`. `LeadIngestionProcessor` passa `WEBHOOK`; `AutomationEngineProcessor`
passa `AUTOMATION`.

### 3.4 Regra de "1 linha por mutação"

`createLead` internamente auto-distribui (chama a engine que faz outro
`save`). **Decisão: 1 linha `LEAD_CREATED`** (a distribuição no create é parte
do mesmo ato). Uma reatribuição posterior via `assignLead` = 1 linha
`LEAD_REASSIGNED`. Documentar essa regra junto do enum para o teste de
critério.

---

## 4. Ações cobertas (`AuditAction` enum)

Mapear cada uma para o método de service (confirmar nomes na §0.3):

| Ação | Ponto | resource_type |
|---|---|---|
| `LEAD_CREATED` | `LeadService.createLead` | lead |
| `LEAD_UPDATED` | `LeadService.updateLead` | lead |
| `LEAD_DELETED` | `LeadService.deleteLead` | lead |
| `LEAD_STAGE_CHANGED` | `LeadService.moveStage` | lead |
| `LEAD_REASSIGNED` | `LeadService.assignLead` / distribuição manual | lead |
| `LEAD_MERGED` | merge de leads | lead |
| `CAMPAIGN_SENT` | envio de campanha WhatsApp em massa | whatsapp_campaign |
| `USER_CREATED` / `USER_UPDATED` / `USER_DELETED` | `UserService` | user |
| `USER_ROLE_CHANGED` / `USER_PERMISSIONS_CHANGED` | `UserService` | user |
| `AI_AGENT_TOGGLED` | toggle IA na conversa/tenant | conversation / tenant |
| `INTEGRATION_CONFIGURED` | WhatsApp/Meta/webhook config | integration |
| `DISTRIBUTION_RULE_CHANGED` | `DistributionRuleService` | distribution_rule |

(Estender conforme §0.3. Fora de escopo agora: notas, anexos, tarefas —
ficam no `lead_activities`/timeline.)

---

## 5. Diff `before`/`after` + mascaramento PII

### 5.1 `DiffCalculator`

- Recebe dois objetos (entidade JPA ou DTO). Serializa cada um para
  `Map<String,Object>` via Jackson (`ObjectMapper.convertValue`).
- Retorna **só os campos que mudaram**: `after` = `{campo: valorNovo}`,
  `before` = `{campo: valorAntigo}` para as mesmas chaves.
- Create → `before = null`, `after` = estado completo (mascarado).
- Delete → `after = null`, `before` = estado completo (mascarado).

### 5.2 PII

- **`password_hash`**: exclusão dura (nunca serializar). Idem tokens,
  `webhook_token`, secrets de integração. Lista negra em `AuditService`.
- **PII mascarável** (telefone, email, documento/CPF): mascarar **o conteúdo
  preservando a detecção de mudança** —
  `{"phone": {"before": "***1234", "after": "***9876"}}`. Se anonimizar
  totalmente, não dá pra investigar a fraude "trocaram o telefone do lead".
- Antes de criar util novo: **grep por máscara/PII já existente** no projeto
  (`mask`, `anonym`, `Pii`).
- Política de máscara configurável por campo (`app.audit.pii-fields`).

---

## 6. API de consulta

### 6.1 Endpoint tenant

`GET /api/v1/audit` — `@PreAuthorize("hasAuthority('AUDIT_VIEW')")`.
Query params: `actorUserId?`, `resourceType?`, `resourceId?`, `action?`,
`requestId?`, `from?`, `to?`, `cursor?`, `limit` (default 50, max 200).

- **Paginação keyset**, não offset. Cursor = `(created_at, id)` do último item.
  `hasNext` via `limit N+1`. **Sem `COUNT(*)`** — a contagem exata sobre a
  tabela de auditoria é o que estoura o orçamento de 1s, não o fetch da página.
- Ordenação fixa `created_at DESC, id DESC` — servida direto por
  `idx_audit_log_tenant_created`.
- Resposta: linhas + `nextCursor`. `before`/`after` como objeto JSON.

### 6.2 Endpoint plataforma

`GET /api/v1/platform/audit` — `@PreAuthorize("hasRole('PLATFORM_ADMIN')")`,
param `tenantId?`. Sem `tenantId` → todos os tenants (RLS em modo escape vazio,
§1.3). Com `tenantId` → setar `TenantContext` para aquele tenant na duração da
query.

### 6.3 Permissão

- `Permission.AUDIT_VIEW` novo no enum.
- `RolePermissions`: atribuir a `TENANT_ADMIN` (e opcionalmente `MANAGER`).
- `PLATFORM_ADMIN` já tem tudo / rota própria por `hasRole`.

---

## 7. Retenção / arquivamento — `AuditRetentionJob`

- `@Scheduled` diário (ex.: `cron` 03:00).
- Config `app.audit.retention-months` (default `24`).
- **Mecanismo (particionamento, §1.1):**
  1. Criar partições futuras que faltarem (mês+1, mês+2).
  2. Reafirmar `REVOKE/GRANT` nessas novas partições.
  3. Para cada partição com `created_at` inteiramente > retenção:
     `ALTER TABLE audit_log DETACH PARTITION audit_log_YYYYMM;`
     → (opcional) exportar para CSV/objeto frio = a parte "arquiva" do spec;
     → `DROP TABLE audit_log_YYYYMM;` (direito de dono, não bloqueado por
       `REVOKE DELETE`).
- Roda como ator `SYSTEM`; **não** audita a si mesmo (evita ruído/loop).
- Sem particionamento (fallback): `DELETE` via segundo role com `DELETE`-only
  nessa tabela — nunca via flag de bypass no trigger.

---

## 8. `lead_activities` vs `audit_log` — permanecem separados

| | `lead_activities` | `audit_log` |
|---|---|---|
| público | timeline do usuário | forense / admin |
| mutável | sim | **não** |
| escopo | tenant | tenant + plataforma |
| campos | tipo, texto | ator, IP, UA, request_id, diff jsonb |

Não unificar. As chamadas `auditService.record(...)` ficam **lado a lado** com
`logActivity(...)` nos mesmos métodos.

---

## 9. Frontend — tela "Auditoria"

- Rota `/audit`, guard `requiredPermission="AUDIT_VIEW"` em
  `frontend/src/routes/index.tsx`. Item no sidebar (`MainLayout`).
- `frontend/src/pages/audit/AuditPage.tsx` + `audit.service.ts` +
  `types/audit.ts`.
- Filtros: ator (select de usuários do tenant), `resourceType` (select),
  `action` (select), período (date range), campo livre `requestId`.
- Tabela paginada (keyset — botão "carregar mais" / scroll infinito com
  `nextCursor`), colunas: data/hora, ator (+role badge), ação, recurso,
  resumo, `request_id` (monospace, clique = filtra por aquele request_id +
  copiar).
- Linha expansível mostrando `before`/`after` diff (JSON lado a lado).
- Versão plataforma: seletor de tenant no topo quando `role === PLATFORM_ADMIN`.
- TanStack Query (`useInfiniteQuery`).

---

## 10. Testes (mapeiam 1:1 aos critérios de pronto)

1. **Cobertura**: para cada `AuditAction`, teste de integração que executa a
   mutação e assere **exatamente 1** linha em `audit_log` com `actor_user_id`
   (ou role de sistema), `request_id` não nulo e `before`/`after` refletindo
   só os campos mudados.
2. **Imutabilidade**: com a conexão da aplicação, `UPDATE audit_log ...` e
   `DELETE FROM audit_log ...` lançam `permission denied`. Se §0.1 achar
   superuser, o teste também cobre o novo role.
3. **RLS**: tenant A não lê linha de tenant B; `PLATFORM_ADMIN` lê ambos.
4. **PII**: `password_hash` nunca aparece; telefone aparece mascarado mas com
   before≠after.
5. **Performance**: seed ~100k linhas, `GET /api/v1/audit` com filtros retorna
   < 1s (medir no CI com `EXPLAIN` conferindo uso de índice + ausência de
   `COUNT`).
6. **request_id cross-boundary**: request HTTP → fila → `LeadIngestionListener`
   cria lead → linha de auditoria carrega o **mesmo** `request_id`.
7. **Retenção**: job com `retention-months=0` destaca/dropa partição antiga;
   partição corrente intacta.

---

## 11. Ordem de execução

1. §0.1 + §0.2 (2 queries SQL) — travam o design da migration.
2. §0.3 grep dos métodos de mutação → fechar `AuditAction`.
3. `V19__audit_log.sql` + entidade JPA
   (`@JdbcTypeCode(SqlTypes.JSON)` para `before`/`after`, sem dep extra).
4. `RequestIdFilter` + `RequestContext` + pattern de log + interceptor axios.
5. `AuditService` + `DiffCalculator` + máscara PII + `AuditAction`.
6. Wiring `auditService.record(...)` nos pontos de §4 (ao lado de
   `logActivity`). Propagação de `request_id` no RabbitMQ.
7. `Permission.AUDIT_VIEW` + `RolePermissions` + endpoints §6.
8. `AuditRetentionJob` + config.
9. Frontend §9.
10. Testes §10.

## 12. Riscos / decisões em aberto

- **§0.1 superuser** — se confirmado, o escopo cresce (novo role, ajuste de
  infra/CI). É o maior risco.
- Volume de `after` em create/delete de entidades grandes (User com muitos
  campos) — limitar tamanho do jsonb? Truncar com marcador.
- Campanha em massa: 1 linha por campanha (não por destinatário).
- Toggle IA: onde vive o estado (conversa vs tenant vs canal) — confirmar na
  §0.3.
