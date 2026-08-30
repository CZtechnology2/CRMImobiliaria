import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  assumeConversation,
  fetchConversationDetail,
  fetchConversations,
  linkConversationToLead,
  sendMessage,
  summarizeConversation,
  transferConversation,
} from '@/services/conversation.service'

const CONVERSATIONS_KEY = ['conversations']
const conversationDetailKey = (id: string) => ['conversations', id]

export function useConversations(leadId?: string) {
  return useQuery({
    queryKey: [...CONVERSATIONS_KEY, leadId ?? null],
    queryFn: () => fetchConversations(leadId),
    refetchInterval: 5000,
  })
}

export function useConversationDetail(id: string | undefined) {
  return useQuery({
    queryKey: conversationDetailKey(id ?? ''),
    queryFn: () => fetchConversationDetail(id as string),
    enabled: !!id,
    refetchInterval: 3000,
  })
}

export function useSendMessage(conversationId: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (content: string) => sendMessage(conversationId, content),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: conversationDetailKey(conversationId) })
      queryClient.invalidateQueries({ queryKey: CONVERSATIONS_KEY })
    },
  })
}

export function useSummarizeConversation(conversationId: string) {
  return useMutation({
    mutationFn: () => summarizeConversation(conversationId),
  })
}

export function useLinkConversationToLead(conversationId: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (leadId: string) => linkConversationToLead(conversationId, leadId),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: conversationDetailKey(conversationId) })
      queryClient.invalidateQueries({ queryKey: CONVERSATIONS_KEY })
    },
  })
}

export function useTransferConversation(conversationId: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (userId: string) => transferConversation(conversationId, userId),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: CONVERSATIONS_KEY }),
  })
}

export function useAssumeConversation(conversationId: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: () => assumeConversation(conversationId),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: conversationDetailKey(conversationId) })
      queryClient.invalidateQueries({ queryKey: CONVERSATIONS_KEY })
    },
  })
}
