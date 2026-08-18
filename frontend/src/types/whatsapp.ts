import type { EntityRef } from '@/types/lead'

export type WhatsAppInstanceStatus = 'CONNECTING' | 'CONNECTED' | 'DISCONNECTED'
export type WhatsAppMessageDirection = 'INBOUND' | 'OUTBOUND'
export type WhatsAppMessageStatus = 'PENDING' | 'SENT' | 'DELIVERED' | 'READ' | 'FAILED'
export type WhatsAppHandlingMode = 'AI' | 'HUMAN'
export type AutoReplyTriggerType = 'KEYWORD' | 'ANY_MESSAGE'
export type BulkCampaignStatus = 'QUEUED' | 'RUNNING' | 'COMPLETED' | 'FAILED'
export type RecipientStatus = 'PENDING' | 'SENT' | 'FAILED'
export type MessageSentiment = 'POSITIVE' | 'NEUTRAL' | 'NEGATIVE'
export type MessageUrgency = 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT'

export const WHATSAPP_INSTANCE_STATUS_LABELS: Record<WhatsAppInstanceStatus, string> = {
  CONNECTING: 'Aguardando pareamento',
  CONNECTED: 'Conectado',
  DISCONNECTED: 'Desconectado',
}

export const BULK_CAMPAIGN_STATUS_LABELS: Record<BulkCampaignStatus, string> = {
  QUEUED: 'Na fila',
  RUNNING: 'Enviando',
  COMPLETED: 'Concluída',
  FAILED: 'Falhou',
}

export interface WhatsAppInstanceRecord {
  id: string
  name: string
  phoneNumber: string | null
  status: WhatsAppInstanceStatus
  qrCodeBase64: string | null
  phonePairingCode: string | null
  aiAgentEnabled: boolean
  lastConnectedAt: string | null
  createdAt: string
}

export interface WhatsAppMessageRecord {
  id: string
  direction: WhatsAppMessageDirection
  content: string
  status: WhatsAppMessageStatus
  sentiment: MessageSentiment | null
  urgency: MessageUrgency | null
  aiGenerated: boolean
  sender: EntityRef | null
  createdAt: string
}

export interface WhatsAppConversationRecord {
  id: string
  instance: EntityRef
  contactPhone: string
  contactName: string | null
  lead: EntityRef | null
  responsible: EntityRef | null
  lastMessage: WhatsAppMessageRecord | null
  lastMessageAt: string | null
  handedOffAt: string | null
  handlingMode: WhatsAppHandlingMode
  createdAt: string
}

export interface WhatsAppConversationDetail {
  conversation: WhatsAppConversationRecord
  messages: WhatsAppMessageRecord[]
}

export interface WhatsAppTemplateRecord {
  id: string
  title: string
  content: string
  createdAt: string
  updatedAt: string
}

export interface WhatsAppTemplatePayload {
  title: string
  content: string
}

export interface WhatsAppAutoReplyRuleRecord {
  id: string
  instanceId: string | null
  triggerType: AutoReplyTriggerType
  keyword: string | null
  responseMessage: string
  active: boolean
  createdAt: string
  updatedAt: string
}

export interface WhatsAppAutoReplyRulePayload {
  instanceId?: string
  triggerType: AutoReplyTriggerType
  keyword?: string
  responseMessage: string
  active: boolean
}

export interface WhatsAppBulkRecipientRecord {
  id: string
  lead: EntityRef | null
  phone: string
  status: RecipientStatus
  errorMessage: string | null
  sentAt: string | null
}

export interface WhatsAppBulkCampaignRecord {
  id: string
  name: string
  instance: EntityRef
  messageContent: string
  status: BulkCampaignStatus
  totalRecipients: number
  sentCount: number
  failedCount: number
  createdAt: string
  completedAt: string | null
}

export interface WhatsAppBulkCampaignDetail {
  campaign: WhatsAppBulkCampaignRecord
  recipients: WhatsAppBulkRecipientRecord[]
}

export interface CreateBulkCampaignPayload {
  instanceId: string
  name: string
  templateId?: string
  messageContent?: string
  leadIds: string[]
}
