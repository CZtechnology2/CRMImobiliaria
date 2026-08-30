import type { Channel } from '@/types/conversation'
import type { WhatsAppInstanceStatus } from '@/types/whatsapp'

export interface MetaInstanceRecord {
  id: string
  channel: Channel
  name: string
  externalAccountId: string | null
  status: WhatsAppInstanceStatus
  aiAgentEnabled: boolean
  lastConnectedAt: string | null
  createdAt: string
}

export interface ConnectMetaInstancePayload {
  name: string
  channel: Extract<Channel, 'INSTAGRAM' | 'MESSENGER'>
  pageId?: string
  igBusinessAccountId?: string
  pageAccessToken: string
}
