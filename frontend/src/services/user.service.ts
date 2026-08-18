import { api } from '@/services/api'
import type { CreateUserPayload, UserRecord } from '@/types/user'

export async function fetchUsers(): Promise<UserRecord[]> {
  const { data } = await api.get<UserRecord[]>('/users')
  return data
}

export async function createUser(payload: CreateUserPayload): Promise<UserRecord> {
  const { data } = await api.post<UserRecord>('/users', payload)
  return data
}

export async function deleteUser(id: string): Promise<void> {
  await api.delete(`/users/${id}`)
}
