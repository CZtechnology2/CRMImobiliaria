import { api } from '@/services/api'
import type { ClientPayload, ClientRecord } from '@/types/client'

export async function fetchClients(): Promise<ClientRecord[]> {
  const { data } = await api.get<ClientRecord[]>('/clients')
  return data
}

export async function createClient(payload: ClientPayload): Promise<ClientRecord> {
  const { data } = await api.post<ClientRecord>('/clients', payload)
  return data
}

export async function updateClient(id: string, payload: ClientPayload): Promise<ClientRecord> {
  const { data } = await api.put<ClientRecord>(`/clients/${id}`, payload)
  return data
}

export async function deleteClient(id: string): Promise<void> {
  await api.delete(`/clients/${id}`)
}
