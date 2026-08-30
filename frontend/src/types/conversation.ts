import type { EntityRef } from '@/types/lead'

export type Channel = 'WHATSAPP' | 'INSTAGRAM' | 'MESSENGER'
export type MessageDirection = 'INBOUND' | 'OUTBOUND'
export type MessageStatus = 'PENDING' | 'SENT' | 'DELIVERED' | 'READ' | 'FAILED'
export type HandlingMode = 'AI' | 'HUMAN'
export type MessageSentiment = 'POSITIVE' | 'NEUTRAL' | 'NEGATIVE'
export type MessageUrgency = 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT'

export const CHANNEL_LABELS: Record<Channel, string> = {
  WHATSAPP: 'WhatsApp',
  INSTAGRAM: 'Instagram',
  MESSENGER: 'Messenger',
}

export interface MessageRecord {
  id: string
  direction: MessageDirection
  content: string
  status: MessageStatus
  sentiment: MessageSentiment | null
  urgency: MessageUrgency | null
  aiGenerated: boolean
  sender: EntityRef | null
  createdAt: string
}

export interface ConversationRecord {
  id: string
  channel: Channel
  instance: EntityRef
  contactIdentifier: string
  contactName: string | null
  lead: EntityRef | null
  responsible: EntityRef | null
  lastMessage: MessageRecord | null
  lastMessageAt: string | null
  handedOffAt: string | null
  handlingMode: HandlingMode
  createdAt: string
}

export interface ConversationDetail {
  conversation: ConversationRecord
  messages: MessageRecord[]
}
