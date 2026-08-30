import type { AttachmentRecord } from '@/types/attachment'
import type { PropertyType } from '@/types/property'

export type LeadSource =
  | 'SITE' | 'LANDING_PAGE' | 'FACEBOOK_ADS' | 'GOOGLE_ADS' | 'INSTAGRAM' | 'FACEBOOK_MESSENGER' | 'WHATSAPP'
  | 'PORTAL_ZAP' | 'PORTAL_VIVAREAL' | 'PORTAL_OLX' | 'REFERRAL' | 'API' | 'IMPORT' | 'MANUAL' | 'OTHER'

export type LeadChannel = 'WHATSAPP' | 'INSTAGRAM' | 'MESSENGER' | 'PHONE' | 'EMAIL' | 'IN_PERSON' | 'OTHER'

export type LeadStatus = 'NEW' | 'CONTACTED' | 'IN_PROGRESS' | 'WON' | 'LOST' | 'MERGED'

export const LEAD_SOURCE_LABELS: Record<LeadSource, string> = {
  SITE: 'Site',
  LANDING_PAGE: 'Landing Page',
  FACEBOOK_ADS: 'Facebook Ads',
  GOOGLE_ADS: 'Google Ads',
  INSTAGRAM: 'Instagram',
  FACEBOOK_MESSENGER: 'Messenger',
  WHATSAPP: 'WhatsApp',
  PORTAL_ZAP: 'Zap Imóveis',
  PORTAL_VIVAREAL: 'Viva Real',
  PORTAL_OLX: 'OLX',
  REFERRAL: 'Indicação',
  API: 'API',
  IMPORT: 'Importação',
  MANUAL: 'Manual',
  OTHER: 'Outro',
}

export const LEAD_STATUS_LABELS: Record<LeadStatus, string> = {
  NEW: 'Novo',
  CONTACTED: 'Contatado',
  IN_PROGRESS: 'Em atendimento',
  WON: 'Ganho',
  LOST: 'Perdido',
  MERGED: 'Mesclado',
}

export interface EntityRef {
  id: string
  label: string | null
}

export interface TagRecord {
  id: string
  name: string
  color: string
}

export interface LeadRecord {
  id: string
  name: string
  email: string | null
  phone: string | null
  source: LeadSource
  channel: LeadChannel | null
  status: LeadStatus
  responsible: EntityRef | null
  client: EntityRef | null
  property: EntityRef | null
  interest: string | null
  city: string | null
  state: string | null
  priceRangeMin: number | null
  priceRangeMax: number | null
  propertyTypeInterest: PropertyType | null
  bedroomsInterest: number | null
  score: number | null
  aiSellChancePercent: number | null
  aiScoreReasoning: string | null
  aiSuggestedAgent: EntityRef | null
  aiSuggestedAgentReasoning: string | null
  aiAnalyzedAt: string | null
  lossReason: string | null
  mergedIntoId: string | null
  lastContactAt: string | null
  nextContactAt: string | null
  pipelineStageId: string | null
  stagePosition: number | null
  distributedAt: string | null
  tags: TagRecord[]
  createdAt: string
  updatedAt: string
}

export interface LeadNoteRecord {
  id: string
  content: string
  author: EntityRef
  createdAt: string
}

export interface LeadActivityRecord {
  id: string
  type: string
  description: string
  actor: EntityRef | null
  createdAt: string
}

export interface LeadDetail {
  lead: LeadRecord
  notes: LeadNoteRecord[]
  activities: LeadActivityRecord[]
  attachments: AttachmentRecord[]
  aiSuggestedProperties: EntityRef[]
}

export interface LeadPayload {
  name: string
  email?: string
  phone?: string
  source: LeadSource
  channel?: LeadChannel
  status?: LeadStatus
  responsibleUserId?: string
  clientId?: string
  propertyId?: string
  interest?: string
  city?: string
  state?: string
  priceRangeMin?: number
  priceRangeMax?: number
  propertyTypeInterest?: PropertyType
  bedroomsInterest?: number
  score?: number
  lossReason?: string
  pipelineStageId?: string
}
