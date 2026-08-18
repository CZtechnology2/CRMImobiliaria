import type { EntityRef } from '@/types/lead'

export type ChatConversationType = 'DIRECT' | 'GROUP'

export interface ChatMessageRecord {
  id: string
  conversationId: string
  sender: EntityRef
  content: string
  createdAt: string
}

export interface ChatConversationRecord {
  id: string
  type: ChatConversationType
  name: string | null
  participants: EntityRef[]
  lastMessage: ChatMessageRecord | null
  unreadCount: number
  createdAt: string
}

export interface CreateConversationPayload {
  participantUserIds: string[]
  name?: string
}
