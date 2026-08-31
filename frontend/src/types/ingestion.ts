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

export interface IngestionLog {
  id: string
  source: string
  integration: string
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
  duplicateCount: number
  errorCount: number
}
