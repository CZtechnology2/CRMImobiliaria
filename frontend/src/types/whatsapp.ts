import type { EntityRef } from '@/types/lead'

export type WhatsAppInstanceStatus = 'CONNECTING' | 'CONNECTED' | 'DISCONNECTED'
export type AutoReplyTriggerType = 'KEYWORD' | 'ANY_MESSAGE'
export type BulkCampaignStatus = 'QUEUED' | 'RUNNING' | 'COMPLETED' | 'FAILED'
export type RecipientStatus = 'PENDING' | 'SENT' | 'FAILED'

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

/**
 * Só a resposta de criação (POST) tem `webhookSecret` — é o segredo que
 * autentica o webhook do WPPConnect para esta instância, exibido uma única
 * vez aqui (list/get nunca devolvem). Ver WhatsAppInstanceCreatedResponse no
 * backend.
 */
export interface WhatsAppInstanceCreatedRecord extends WhatsAppInstanceRecord {
  webhookSecret: string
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
