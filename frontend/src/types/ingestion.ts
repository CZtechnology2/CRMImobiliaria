import type { LeadSource } from '@/types/lead'

export interface WebhookConfig {
  webhookToken: string
}

export type IngestionStatus = 'QUEUED' | 'PROCESSED' | 'DUPLICATE' | 'FAILED'

export const INGESTION_STATUS_LABELS: Record<IngestionStatus, string> = {
  QUEUED: 'Na fila',
  PROCESSED: 'Processado',
  DUPLICATE: 'Duplicado',
  FAILED: 'Falhou',
}

/** Por qual porta de entrada o payload chegou — ver `IngestionChannel` no backend. */
export type IngestionChannel = 'GENERIC' | 'FACEBOOK_LEAD_ADS' | 'GOOGLE_ADS' | 'CSV_IMPORT'

export const INGESTION_CHANNEL_LABELS: Record<IngestionChannel, string> = {
  GENERIC: 'Webhook genérico',
  FACEBOOK_LEAD_ADS: 'Facebook Lead Ads',
  GOOGLE_ADS: 'Google Ads',
  CSV_IMPORT: 'Importação CSV',
}

export interface IngestionLog {
  id: string
  source: LeadSource
  integration: IngestionChannel
  status: IngestionStatus
  errorMessage: string | null
  leadId: string | null
  createdAt: string
  processedAt: string | null
}

export interface ImportPreview {
  columns: string[]
  sampleRows: string[][]
}

export interface ImportMapping {
  mapping: Record<string, string>
  defaultSource: LeadSource
}

export interface ImportResult {
  totalRows: number
  queuedCount: number
  errorCount: number
}
