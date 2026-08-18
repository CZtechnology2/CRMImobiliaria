import { api } from '@/services/api'
import type { ImportMapping, ImportPreview, ImportResult, IngestionLog, WebhookConfig } from '@/types/ingestion'

export async function fetchWebhookConfig(): Promise<WebhookConfig> {
  const { data } = await api.get<WebhookConfig>('/webhooks/config')
  return data
}

export async function regenerateWebhookToken(): Promise<WebhookConfig> {
  const { data } = await api.post<WebhookConfig>('/webhooks/config/regenerate')
  return data
}

export async function fetchIngestionLogs(): Promise<IngestionLog[]> {
  const { data } = await api.get<IngestionLog[]>('/webhooks/config/logs')
  return data
}

export async function previewImportFile(file: File): Promise<ImportPreview> {
  const formData = new FormData()
  formData.append('file', file)
  const { data } = await api.post<ImportPreview>('/leads/import/preview', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  })
  return data
}

export async function importLeadsFile(file: File, mapping: ImportMapping): Promise<ImportResult> {
  const formData = new FormData()
  formData.append('file', file)
  formData.append('mapping', JSON.stringify(mapping))
  const { data } = await api.post<ImportResult>('/leads/import', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  })
  return data
}
