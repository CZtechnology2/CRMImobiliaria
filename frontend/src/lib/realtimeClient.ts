import { Client, type IMessage, type StompSubscription } from '@stomp/stompjs'
import { getAccessToken } from '@/services/api'

type Listener = (payload: unknown) => void

let client: Client | null = null
const listenersByDestination = new Map<string, Set<Listener>>()
const activeSubscriptions = new Map<string, StompSubscription>()

function resolveSocketUrl(): string {
  const apiUrl = import.meta.env.VITE_API_URL ?? '/api/v1'
  if (apiUrl.startsWith('http')) {
    return apiUrl.replace(/\/api\/v1\/?$/, '').replace(/^http/, 'ws') + '/ws'
  }
  const wsProtocol = window.location.protocol === 'https:' ? 'wss' : 'ws'
  return `${wsProtocol}://${window.location.host}/ws`
}

function subscribeInternal(destination: string) {
  if (!client?.connected || activeSubscriptions.has(destination)) return
  const subscription = client.subscribe(destination, (message: IMessage) => {
    let payload: unknown = message.body
    try {
      payload = message.body ? JSON.parse(message.body) : null
    } catch {
      // payload não é JSON — entrega o texto cru mesmo
    }
    listenersByDestination.get(destination)?.forEach((listener) => listener(payload))
  })
  activeSubscriptions.set(destination, subscription)
}

/**
 * Conecta o cliente STOMP (idempotente — chamadas repetidas não abrem novas
 * conexões). O token é lido em cada tentativa de conexão via beforeConnect,
 * nunca fixado na primeira chamada, para sobreviver a refresh de sessão.
 */
export function connectRealtime() {
  if (client) return
  client = new Client({
    brokerURL: resolveSocketUrl(),
    reconnectDelay: 4000,
    heartbeatIncoming: 10000,
    heartbeatOutgoing: 10000,
    debug: () => {},
    beforeConnect: () => {
      const token = getAccessToken()
      if (client) {
        client.connectHeaders = token ? { Authorization: `Bearer ${token}` } : {}
      }
    },
    onConnect: () => {
      for (const destination of listenersByDestination.keys()) {
        subscribeInternal(destination)
      }
    },
  })
  client.activate()
}

export function disconnectRealtime() {
  activeSubscriptions.clear()
  listenersByDestination.clear()
  client?.deactivate()
  client = null
}

/** Assina um destino e devolve a função de cancelamento. Múltiplos listeners no mesmo destino reaproveitam a mesma inscrição de rede. */
export function subscribeRealtime<T = unknown>(destination: string, listener: (payload: T) => void): () => void {
  if (!listenersByDestination.has(destination)) {
    listenersByDestination.set(destination, new Set())
  }
  listenersByDestination.get(destination)!.add(listener as Listener)
  subscribeInternal(destination)

  return () => {
    const listeners = listenersByDestination.get(destination)
    listeners?.delete(listener as Listener)
    if (listeners && listeners.size === 0) {
      activeSubscriptions.get(destination)?.unsubscribe()
      activeSubscriptions.delete(destination)
      listenersByDestination.delete(destination)
    }
  }
}
