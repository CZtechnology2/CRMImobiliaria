import { api } from '@/services/api'
import type { AuditActionOption, AuditFilters, AuditPage } from '@/types/audit'

function toParams(filters: AuditFilters, cursor: string | null, limit: number) {
  const params: Record<string, string> = { limit: String(limit) }
  if (cursor) params.cursor = cursor
  for (const [key, value] of Object.entries(filters)) {
    if (value) params[key] = value
  }
  return params
}

export async function fetchAudit(
  filters: AuditFilters,
  cursor: string | null,
  limit = 50,
): Promise<AuditPage> {
  const { data } = await api.get<AuditPage>('/audit', { params: toParams(filters, cursor, limit) })
  return data
}

export async function fetchAuditActions(): Promise<AuditActionOption[]> {
  const { data } = await api.get<AuditActionOption[]>('/audit/actions')
  return data
}
