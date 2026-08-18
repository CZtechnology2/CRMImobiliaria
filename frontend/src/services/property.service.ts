import { api } from '@/services/api'
import type { AttachmentRecord, MediaType } from '@/types/attachment'
import type { PropertyPayload, PropertyRecord, PropertyStatus, PropertyType } from '@/types/property'

export interface PropertyFilters {
  status?: PropertyStatus
  type?: PropertyType
  city?: string
  search?: string
}

export async function fetchProperties(filters: PropertyFilters = {}): Promise<PropertyRecord[]> {
  const { data } = await api.get<PropertyRecord[]>('/properties', { params: filters })
  return data
}

export async function fetchProperty(id: string): Promise<PropertyRecord> {
  const { data } = await api.get<PropertyRecord>(`/properties/${id}`)
  return data
}

export async function createProperty(payload: PropertyPayload): Promise<PropertyRecord> {
  const { data } = await api.post<PropertyRecord>('/properties', payload)
  return data
}

export async function updateProperty(id: string, payload: PropertyPayload): Promise<PropertyRecord> {
  const { data } = await api.put<PropertyRecord>(`/properties/${id}`, payload)
  return data
}

export async function deleteProperty(id: string): Promise<void> {
  await api.delete(`/properties/${id}`)
}

export async function uploadPropertyMedia(id: string, file: File, mediaType: MediaType): Promise<AttachmentRecord> {
  const formData = new FormData()
  formData.append('file', file)
  const { data } = await api.post<AttachmentRecord>(`/properties/${id}/media`, formData, {
    params: { mediaType },
    headers: { 'Content-Type': 'multipart/form-data' },
  })
  return data
}
