import { api } from '@/services/api'
import type { ConversationSummaryResult } from '@/types/ai'
import type { ConversationDetail, ConversationRecord, MessageRecord } from '@/types/conversation'

export async function fetchConversations(leadId?: string): Promise<ConversationRecord[]> {
  const { data } = await api.get<ConversationRecord[]>('/conversations', { params: { leadId } })
  return data
}

export async function fetchConversationDetail(id: string): Promise<ConversationDetail> {
  const { data } = await api.get<ConversationDetail>(`/conversations/${id}`)
  return data
}

export async function sendMessage(conversationId: string, content: string): Promise<MessageRecord> {
  const { data } = await api.post<MessageRecord>(`/conversations/${conversationId}/messages`, { content })
  return data
}

export async function linkConversationToLead(conversationId: string, leadId: string): Promise<ConversationRecord> {
  const { data } = await api.post<ConversationRecord>(`/conversations/${conversationId}/link-lead`, { leadId })
  return data
}

export async function transferConversation(conversationId: string, userId: string): Promise<ConversationRecord> {
  const { data } = await api.post<ConversationRecord>(`/conversations/${conversationId}/transfer`, { userId })
  return data
}

export async function assumeConversation(conversationId: string): Promise<ConversationRecord> {
  const { data } = await api.post<ConversationRecord>(`/conversations/${conversationId}/assume`)
  return data
}

export async function summarizeConversation(conversationId: string): Promise<ConversationSummaryResult> {
  const { data } = await api.get<ConversationSummaryResult>(`/conversations/${conversationId}/ai/summary`)
  return data
}
