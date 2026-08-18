import { api } from '@/services/api'
import type { TagRecord } from '@/types/lead'

export async function fetchTags(): Promise<TagRecord[]> {
  const { data } = await api.get<TagRecord[]>('/tags')
  return data
}

export async function createTag(name: string, color?: string): Promise<TagRecord> {
  const { data } = await api.post<TagRecord>('/tags', { name, color })
  return data
}
