import { useCallback } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useRealtimeSubscription } from '@/hooks/useRealtime'
import { createConversation, fetchConversations, fetchMessages, markConversationRead, sendMessage } from '@/services/chat.service'
import { useAuth } from '@/store/auth-store'
import type { ChatMessageRecord } from '@/types/chat'

const CONVERSATIONS_QUERY_KEY = ['chat', 'conversations']
const messagesKey = (conversationId: string) => ['chat', 'conversations', conversationId, 'messages']

export function useConversations() {
  // refetchInterval é a rede de segurança; a lista some por push em useChatRealtime.
  return useQuery({ queryKey: CONVERSATIONS_QUERY_KEY, queryFn: fetchConversations, refetchInterval: 30000 })
}

/** Assina mensagens novas endereçadas ao usuário logado, chame uma vez perto da raiz do app (ver ChatPage). */
export function useChatRealtime() {
  const { user } = useAuth()
  const queryClient = useQueryClient()

  const onMessage = useCallback(
    (message: ChatMessageRecord) => {
      queryClient.invalidateQueries({ queryKey: messagesKey(message.conversationId) })
      queryClient.invalidateQueries({ queryKey: CONVERSATIONS_QUERY_KEY })
    },
    [queryClient],
  )

  useRealtimeSubscription<ChatMessageRecord>(user ? '/user/queue/chat' : null, onMessage)
}

export function useCreateConversation() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: createConversation,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: CONVERSATIONS_QUERY_KEY }),
  })
}

export function useMessages(conversationId: string | undefined) {
  return useQuery({
    queryKey: messagesKey(conversationId ?? ''),
    queryFn: () => fetchMessages(conversationId as string),
    enabled: !!conversationId,
    refetchInterval: 3000,
  })
}

export function useSendMessage(conversationId: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (content: string) => sendMessage(conversationId, content),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: messagesKey(conversationId) })
      queryClient.invalidateQueries({ queryKey: CONVERSATIONS_QUERY_KEY })
    },
  })
}

export function useMarkConversationRead() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: markConversationRead,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: CONVERSATIONS_QUERY_KEY }),
  })
}
