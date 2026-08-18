import { api } from '@/services/api'
import type { AttachmentRecord } from '@/types/attachment'
import type { GenerateMessageResult } from '@/types/ai'
import type { LeadDetail, LeadNoteRecord, LeadPayload, LeadRecord, LeadSource, LeadStatus } from '@/types/lead'

export interface LeadFilters {
  status?: LeadStatus
  source?: LeadSource
  responsibleUserId?: string
  city?: string
  search?: string
}

export async function fetchLeads(filters: LeadFilters = {}): Promise<LeadRecord[]> {
  const { data } = await api.get<LeadRecord[]>('/leads', { params: filters })
  return data
}

export async function fetchLeadDetail(id: string): Promise<LeadDetail> {
  const { data } = await api.get<LeadDetail>(`/leads/${id}`)
  return data
}

export async function createLead(payload: LeadPayload): Promise<LeadRecord> {
  const { data } = await api.post<LeadRecord>('/leads', payload)
  return data
}

export async function updateLead(id: string, payload: LeadPayload): Promise<LeadRecord> {
  const { data } = await api.put<LeadRecord>(`/leads/${id}`, payload)
  return data
}

export async function deleteLead(id: string): Promise<void> {
  await api.delete(`/leads/${id}`)
}

export async function addLeadNote(id: string, content: string): Promise<LeadNoteRecord> {
  const { data } = await api.post<LeadNoteRecord>(`/leads/${id}/notes`, { content })
  return data
}

export async function addLeadTag(id: string, tagId: string): Promise<LeadRecord> {
  const { data } = await api.post<LeadRecord>(`/leads/${id}/tags/${tagId}`)
  return data
}

export async function removeLeadTag(id: string, tagId: string): Promise<LeadRecord> {
  const { data } = await api.delete<LeadRecord>(`/leads/${id}/tags/${tagId}`)
  return data
}

export async function uploadLeadAttachment(id: string, file: File): Promise<AttachmentRecord> {
  const formData = new FormData()
  formData.append('file', file)
  const { data } = await api.post<AttachmentRecord>(`/leads/${id}/attachments`, formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  })
  return data
}

export async function mergeLeads(sourceId: string, targetId: string): Promise<LeadRecord> {
  const { data } = await api.post<LeadRecord>(`/leads/${sourceId}/merge/${targetId}`)
  return data
}

export async function moveLeadStage(id: string, stageId: string, position: number): Promise<LeadRecord> {
  const { data } = await api.patch<LeadRecord>(`/leads/${id}/stage`, { stageId, position })
  return data
}

export async function assignLead(id: string, userId: string): Promise<LeadRecord> {
  const { data } = await api.post<LeadRecord>(`/leads/${id}/assign`, { userId })
  return data
}

export async function distributeLead(id: string): Promise<LeadRecord> {
  const { data } = await api.post<LeadRecord>(`/leads/${id}/distribute`)
  return data
}

export async function generateLeadMessage(id: string, instruction?: string): Promise<GenerateMessageResult> {
  const { data } = await api.post<GenerateMessageResult>(`/leads/${id}/ai/messages/generate`, { instruction })
  return data
}
