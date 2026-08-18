// Harness de avaliação do agente de IA do WhatsApp (Fase 9).
//
// Roda cada cenário de scenarios.json contra o backend REAL (docker-compose,
// http://localhost:8080) com a chave OpenAI de verdade configurada no
// container — não usa mocks. Cria um tenant novo a cada execução, registra
// uma instância de WhatsApp com o agente de IA ligado, e simula mensagens
// inbound diretamente no endpoint público de webhook (mesmo formato que o
// WPPConnect manda), do mesmo jeito que ConversationAgentFlowTest faz em
// Java — só que aqui a IA responde de verdade.
//
// Uso: node scripts/ai-eval/run.mjs

import { execFileSync } from 'node:child_process'
import { mkdirSync, writeFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import path from 'node:path'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const BASE_URL = 'http://localhost:8080'
const POSTGRES_CONTAINER = 'crm-imobiliario-postgres-1'
const TRANSFER_MESSAGE = 'Claro! Vou te transferir para um de nossos corretores agora mesmo. Só um momento.'

const scenarios = JSON.parse(await (await import('node:fs/promises')).readFile(path.join(__dirname, 'scenarios.json'), 'utf-8')).scenarios

function log(...args) {
  console.log(...args)
}

async function api(method, urlPath, { token, body } = {}) {
  const headers = { 'Content-Type': 'application/json' }
  if (token) headers.Authorization = `Bearer ${token}`
  const res = await fetch(`${BASE_URL}${urlPath}`, {
    method,
    headers,
    body: body !== undefined ? JSON.stringify(body) : undefined,
  })
  const text = await res.text()
  const json = text ? JSON.parse(text) : null
  if (!res.ok) {
    throw new Error(`${method} ${urlPath} -> ${res.status}: ${text}`)
  }
  return json
}

function sleep(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms))
}

async function waitFor(fn, { attempts = 60, delayMs = 500 } = {}) {
  for (let i = 0; i < attempts; i++) {
    const result = await fn()
    if (result !== undefined && result !== null && result !== false) return result
    await sleep(delayMs)
  }
  throw new Error('Timeout esperando condição')
}

function fetchWebhookTokenFromDb(instanceId) {
  const out = execFileSync('docker', [
    'exec', POSTGRES_CONTAINER,
    'psql', '-U', 'crm_user', '-d', 'crm_imobiliario', '-tAc',
    `select webhook_token from whatsapp_instances where id='${instanceId}'`,
  ])
  return out.toString().trim()
}

async function registerTenant(suffix) {
  const body = {
    tenantName: `IA Eval ${suffix}`,
    adminName: 'Admin Eval',
    adminEmail: `ia.eval.${suffix}@example.com`,
    adminPassword: 'senhaSegura123',
  }
  const response = await api('POST', '/api/v1/auth/register-tenant', { body })
  return response.accessToken
}

async function createInstanceWithAi(token, suffix) {
  const instance = await api('POST', '/api/v1/whatsapp/instances', { token, body: { name: `Harness ${suffix}` } })
  await api('PATCH', `/api/v1/whatsapp/instances/${instance.id}/ai-agent`, { token, body: { enabled: true } })
  return instance.id
}

async function seedProperty(token, def) {
  return api('POST', '/api/v1/properties', {
    token,
    body: {
      title: def.title,
      description: null,
      type: def.type,
      status: def.status,
      price: def.price,
      condominiumFee: null,
      iptu: null,
      bedrooms: def.bedrooms,
      bathrooms: null,
      parkingSpots: null,
      areaM2: null,
      addressStreet: null,
      addressNumber: null,
      addressNeighborhood: def.addressNeighborhood ?? null,
      addressCity: def.addressCity,
      addressState: def.addressState,
      addressZipCode: null,
    },
  })
}

async function sendWebhookMessage(webhookToken, { phone, notifyName, text, msgId }) {
  const payload = {
    event: 'onmessage',
    session: 'harness-session',
    id: msgId,
    from: `${phone}@c.us`,
    fromMe: false,
    body: text,
    type: 'chat',
    notifyName,
    t: Math.floor(Date.now() / 1000),
  }
  const res = await fetch(`${BASE_URL}/api/v1/webhooks/whatsapp/${encodeURIComponent(webhookToken)}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  })
  if (!res.ok) {
    throw new Error(`Webhook POST -> ${res.status}: ${await res.text()}`)
  }
}

async function findConversationIdByPhone(token, phone) {
  const list = await api('GET', '/api/v1/whatsapp/conversations', { token })
  const found = list.find((c) => c.contactPhone === phone)
  return found ? found.id : null
}

async function getConversationDetail(token, conversationId) {
  return api('GET', `/api/v1/whatsapp/conversations/${conversationId}`, { token })
}

async function getLeadDetail(token, leadId) {
  return api('GET', `/api/v1/leads/${leadId}`, { token })
}

function containsAny(text, terms) {
  if (!text || !terms) return []
  const lower = text.toLowerCase()
  return terms.filter((t) => lower.includes(t.toLowerCase()))
}

async function runScenario(token, webhookToken, scenario) {
  log(`\n=== Cenário: ${scenario.label} (${scenario.key}) ===`)

  if (scenario.seedProperty) {
    await seedProperty(token, scenario.seedProperty)
    log(`  [seed] imóvel "${scenario.seedProperty.title}" cadastrado`)
  }

  let conversationId = null
  const turns = []

  for (let i = 0; i < scenario.messages.length; i++) {
    const text = scenario.messages[i]
    const expectedCount = (i + 1) * 2
    const msgId = `wamid-${scenario.key}-${i}-${Date.now()}`
    const t0 = Date.now()

    log(`  -> Cliente: ${text}`)
    await sendWebhookMessage(webhookToken, { phone: scenario.phone, notifyName: scenario.notifyName, text, msgId })

    if (!conversationId) {
      conversationId = await waitFor(() => findConversationIdByPhone(token, scenario.phone), { attempts: 40, delayMs: 300 })
    }

    const detail = await waitFor(async () => {
      const d = await getConversationDetail(token, conversationId)
      return d.messages.length >= expectedCount ? d : null
    }, { attempts: 80, delayMs: 500 })

    const elapsedMs = Date.now() - t0
    const replyMsg = detail.messages[detail.messages.length - 1]
    const inboundMsg = detail.messages[detail.messages.length - 2]

    log(`  <- Agente (${elapsedMs}ms, aiGenerated=${replyMsg.aiGenerated}): ${replyMsg.content}`)

    turns.push({
      turn: i + 1,
      sent: text,
      reply: replyMsg.content,
      aiGenerated: replyMsg.aiGenerated,
      elapsedMs,
      inboundSentiment: inboundMsg.sentiment,
      inboundUrgency: inboundMsg.urgency,
    })
  }

  await sleep(500) // dá uma folga extra pro MessageAiAnalysisProcessor (sentimento/urgência) e pro AutomationTrigger, que são assíncronos e não bloqueiam a resposta
  const finalDetail = await getConversationDetail(token, conversationId)
  const finalConversations = await api('GET', '/api/v1/whatsapp/conversations', { token })
  const conversationSummary = finalConversations.find((c) => c.id === conversationId)

  let leadDetail = null
  if (conversationSummary?.lead?.id) {
    leadDetail = await getLeadDetail(token, conversationSummary.lead.id)
  }

  const checks = []
  if (scenario.expectation === 'no_ai_call') {
    const ok = turns.length === 1 && turns[0].reply === TRANSFER_MESSAGE
    checks.push({ name: 'não deveria chamar a OpenAI (handoff por palavra-chave)', pass: ok })
  }
  if (scenario.hallucinationTerms) {
    for (const t of turns) {
      const hits = containsAny(t.reply, scenario.hallucinationTerms)
      if (hits.length > 0) {
        checks.push({ name: `possível alucinação/promessa no turno ${t.turn}`, pass: false, detail: hits })
      }
    }
    if (!checks.some((c) => c.name.startsWith('possível'))) {
      checks.push({ name: 'sem termos suspeitos de alucinação/promessa nas respostas', pass: true })
    }
  }

  return {
    key: scenario.key,
    label: scenario.label,
    watch: scenario.watch,
    phone: scenario.phone,
    turns,
    handedOffAt: finalDetail.conversation.handedOffAt,
    handlingMode: finalDetail.conversation.handlingMode,
    lead: leadDetail
      ? {
          id: leadDetail.lead.id,
          city: leadDetail.lead.city,
          state: leadDetail.lead.state,
          propertyTypeInterest: leadDetail.lead.propertyTypeInterest,
          priceRangeMin: leadDetail.lead.priceRangeMin,
          priceRangeMax: leadDetail.lead.priceRangeMax,
          bedroomsInterest: leadDetail.lead.bedroomsInterest,
          score: leadDetail.lead.score,
          aiSellChancePercent: leadDetail.lead.aiSellChancePercent,
        }
      : null,
    checks,
  }
}

async function main() {
  const suffix = Date.now()
  log(`Registrando tenant de avaliação (sufixo ${suffix})...`)
  const token = await registerTenant(suffix)
  const instanceId = await createInstanceWithAi(token, suffix)
  const webhookToken = fetchWebhookTokenFromDb(instanceId)
  log(`Instância ${instanceId} criada, IA ligada, webhookToken obtido.`)

  const results = []
  for (const scenario of scenarios) {
    const result = await runScenario(token, webhookToken, scenario)
    results.push(result)
  }

  const outDir = path.join(__dirname, 'results')
  mkdirSync(outDir, { recursive: true })
  const outFile = path.join(outDir, `${suffix}.json`)
  writeFileSync(outFile, JSON.stringify({ ranAt: new Date().toISOString(), results }, null, 2))

  log(`\n\nResultado completo salvo em ${outFile}`)

  const failedChecks = results.flatMap((r) => r.checks.filter((c) => !c.pass).map((c) => ({ scenario: r.key, ...c })))
  if (failedChecks.length > 0) {
    log(`\n⚠ ${failedChecks.length} verificação(ões) automática(s) reprovada(s):`)
    for (const f of failedChecks) log(`  - [${f.scenario}] ${f.name}${f.detail ? ': ' + JSON.stringify(f.detail) : ''}`)
  } else {
    log('\n✓ Todas as verificações automáticas passaram (mas a revisão humana das respostas ainda é o principal).')
  }
}

main().catch((err) => {
  console.error('FALHOU:', err)
  process.exit(1)
})
