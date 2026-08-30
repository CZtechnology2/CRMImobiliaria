import { api } from '@/services/api'
import type {
  CreateBulkCampaignPayload,
  RegisterOptOutPayload,
  WhatsAppAutoReplyRulePayload,
  WhatsAppAutoReplyRuleRecord,
  WhatsAppBulkCampaignDetail,
  WhatsAppBulkCampaignRecord,
  WhatsAppInstanceRecord,
  WhatsAppOptOutRecord,
  WhatsAppTemplatePayload,
  WhatsAppTemplateRecord,
} from '@/types/whatsapp'

export async function fetchInstances(): Promise<WhatsAppInstanceRecord[]> {
  const { data } = await api.get<WhatsAppInstanceRecord[]>('/whatsapp/instances')
  return data
}

export async function connectInstance(name: string, pairingPhoneNumber?: string): Promise<WhatsAppInstanceRecord> {
  const { data } = await api.post<WhatsAppInstanceRecord>('/whatsapp/instances', { name, pairingPhoneNumber })
  return data
}

export async function refreshInstanceQrCode(id: string): Promise<WhatsAppInstanceRecord> {
  const { data } = await api.post<WhatsAppInstanceRecord>(`/whatsapp/instances/${id}/refresh-qr`)
  return data
}

export async function syncInstanceStatus(id: string): Promise<WhatsAppInstanceRecord> {
  const { data } = await api.post<WhatsAppInstanceRecord>(`/whatsapp/instances/${id}/sync-status`)
  return data
}

export async function disconnectInstance(id: string): Promise<void> {
  await api.delete(`/whatsapp/instances/${id}`)
}

export async function setInstanceAiAgentEnabled(id: string, enabled: boolean): Promise<WhatsAppInstanceRecord> {
  const { data } = await api.patch<WhatsAppInstanceRecord>(`/whatsapp/instances/${id}/ai-agent`, { enabled })
  return data
}

export async function fetchTemplates(): Promise<WhatsAppTemplateRecord[]> {
  const { data } = await api.get<WhatsAppTemplateRecord[]>('/whatsapp/templates')
  return data
}

export async function createTemplate(payload: WhatsAppTemplatePayload): Promise<WhatsAppTemplateRecord> {
  const { data } = await api.post<WhatsAppTemplateRecord>('/whatsapp/templates', payload)
  return data
}

export async function updateTemplate(id: string, payload: WhatsAppTemplatePayload): Promise<WhatsAppTemplateRecord> {
  const { data } = await api.put<WhatsAppTemplateRecord>(`/whatsapp/templates/${id}`, payload)
  return data
}

export async function deleteTemplate(id: string): Promise<void> {
  await api.delete(`/whatsapp/templates/${id}`)
}

export async function fetchAutoReplyRules(): Promise<WhatsAppAutoReplyRuleRecord[]> {
  const { data } = await api.get<WhatsAppAutoReplyRuleRecord[]>('/whatsapp/auto-reply-rules')
  return data
}

export async function createAutoReplyRule(payload: WhatsAppAutoReplyRulePayload): Promise<WhatsAppAutoReplyRuleRecord> {
  const { data } = await api.post<WhatsAppAutoReplyRuleRecord>('/whatsapp/auto-reply-rules', payload)
  return data
}

export async function updateAutoReplyRule(id: string, payload: WhatsAppAutoReplyRulePayload): Promise<WhatsAppAutoReplyRuleRecord> {
  const { data } = await api.put<WhatsAppAutoReplyRuleRecord>(`/whatsapp/auto-reply-rules/${id}`, payload)
  return data
}

export async function deleteAutoReplyRule(id: string): Promise<void> {
  await api.delete(`/whatsapp/auto-reply-rules/${id}`)
}

export async function fetchBulkCampaigns(): Promise<WhatsAppBulkCampaignRecord[]> {
  const { data } = await api.get<WhatsAppBulkCampaignRecord[]>('/whatsapp/bulk-campaigns')
  return data
}

export async function fetchBulkCampaignDetail(id: string): Promise<WhatsAppBulkCampaignDetail> {
  const { data } = await api.get<WhatsAppBulkCampaignDetail>(`/whatsapp/bulk-campaigns/${id}`)
  return data
}

export async function createBulkCampaign(payload: CreateBulkCampaignPayload): Promise<WhatsAppBulkCampaignRecord> {
  const { data } = await api.post<WhatsAppBulkCampaignRecord>('/whatsapp/bulk-campaigns', payload)
  return data
}

export async function fetchOptOuts(phone?: string): Promise<WhatsAppOptOutRecord[]> {
  const { data } = await api.get<WhatsAppOptOutRecord[]>('/whatsapp/opt-outs', { params: phone ? { phone } : undefined })
  return data
}

export async function createOptOut(payload: RegisterOptOutPayload): Promise<WhatsAppOptOutRecord> {
  const { data } = await api.post<WhatsAppOptOutRecord>('/whatsapp/opt-outs', payload)
  return data
}

export async function deleteOptOut(id: string): Promise<void> {
  await api.delete(`/whatsapp/opt-outs/${id}`)
}
