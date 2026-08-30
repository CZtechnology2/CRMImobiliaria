import { api } from '@/services/api'
import type { ConnectMetaInstancePayload, MetaInstanceRecord } from '@/types/meta'

export async function fetchMetaInstances(): Promise<MetaInstanceRecord[]> {
  const { data } = await api.get<MetaInstanceRecord[]>('/meta/instances')
  return data
}

export async function connectMetaInstance(payload: ConnectMetaInstancePayload): Promise<MetaInstanceRecord> {
  const { data } = await api.post<MetaInstanceRecord>('/meta/instances', payload)
  return data
}

export async function setMetaInstanceAiAgentEnabled(id: string, enabled: boolean): Promise<MetaInstanceRecord> {
  const { data } = await api.patch<MetaInstanceRecord>(`/meta/instances/${id}/ai-agent`, { enabled })
  return data
}

export async function disconnectMetaInstance(id: string): Promise<void> {
  await api.delete(`/meta/instances/${id}`)
}
