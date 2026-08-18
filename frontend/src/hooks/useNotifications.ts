import { useCallback } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useRealtimeSubscription } from '@/hooks/useRealtime'
import { fetchNotifications, fetchUnreadCount, markAllNotificationsRead, markNotificationRead } from '@/services/notification.service'
import { useAuth } from '@/store/auth-store'

const NOTIFICATIONS_QUERY_KEY = ['notifications']
const UNREAD_COUNT_QUERY_KEY = ['notifications', 'unread-count']

export function useNotifications() {
  // refetchInterval fica como rede de segurança — a atualização de verdade
  // vem do push em useNotificationRealtime (ver AppHeader/MainLayout).
  return useQuery({ queryKey: NOTIFICATIONS_QUERY_KEY, queryFn: fetchNotifications, refetchInterval: 60000 })
}

export function useUnreadNotificationCount() {
  return useQuery({ queryKey: UNREAD_COUNT_QUERY_KEY, queryFn: fetchUnreadCount, refetchInterval: 60000 })
}

/** Assina a fila privada de notificações do usuário logado; chamar uma vez perto da raiz do app (ver AppHeader). */
export function useNotificationRealtime() {
  const { user } = useAuth()
  const queryClient = useQueryClient()

  const onNotification = useCallback(() => {
    queryClient.invalidateQueries({ queryKey: NOTIFICATIONS_QUERY_KEY })
    queryClient.invalidateQueries({ queryKey: UNREAD_COUNT_QUERY_KEY })
  }, [queryClient])

  useRealtimeSubscription(user ? '/user/queue/notifications' : null, onNotification)
}

export function useMarkNotificationRead() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: markNotificationRead,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: NOTIFICATIONS_QUERY_KEY })
      queryClient.invalidateQueries({ queryKey: UNREAD_COUNT_QUERY_KEY })
    },
  })
}

export function useMarkAllNotificationsRead() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: markAllNotificationsRead,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: NOTIFICATIONS_QUERY_KEY })
      queryClient.invalidateQueries({ queryKey: UNREAD_COUNT_QUERY_KEY })
    },
  })
}
