import { api } from '@/services/api'
import type { ChatConversationRecord, ChatMessageRecord, CreateConversationPayload } from '@/types/chat'

export async function fetchConversations(): Promise<ChatConversationRecord[]> {
  const { data } = await api.get<ChatConversationRecord[]>('/chat/conversations')
  return data
}

export async function createConversation(payload: CreateConversationPayload): Promise<ChatConversationRecord> {
  const { data } = await api.post<ChatConversationRecord>('/chat/conversations', payload)
  return data
}

export async function fetchMessages(conversationId: string): Promise<ChatMessageRecord[]> {
  const { data } = await api.get<ChatMessageRecord[]>(`/chat/conversations/${conversationId}/messages`)
  return data
}

export async function sendMessage(conversationId: string, content: string): Promise<ChatMessageRecord> {
  const { data } = await api.post<ChatMessageRecord>(`/chat/conversations/${conversationId}/messages`, { content })
  return data
}

export async function markConversationRead(conversationId: string): Promise<void> {
  await api.post(`/chat/conversations/${conversationId}/read`)
}
