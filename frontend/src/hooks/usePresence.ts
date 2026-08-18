import { useCallback } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useRealtimeSubscription } from '@/hooks/useRealtime'
import { fetchOnlinePresence } from '@/services/presence.service'
import { useAuth } from '@/store/auth-store'
import type { PresenceEvent, PresenceSnapshot } from '@/types/presence'

const PRESENCE_QUERY_KEY = ['presence', 'online']

/** Snapshot inicial via REST + patches em tempo real via STOMP conforme corretores conectam/desconectam. */
export function useOnlineAgents() {
  const { user } = useAuth()
  const queryClient = useQueryClient()
  const query = useQuery({ queryKey: PRESENCE_QUERY_KEY, queryFn: fetchOnlinePresence, enabled: !!user })

  const onPresenceEvent = useCallback(
    (event: PresenceEvent) => {
      queryClient.setQueryData<PresenceSnapshot>(PRESENCE_QUERY_KEY, (current) => {
        const ids = new Set(current?.onlineUserIds ?? [])
        if (event.online) ids.add(event.userId)
        else ids.delete(event.userId)
        return { onlineUserIds: Array.from(ids) }
      })
    },
    [queryClient],
  )

  useRealtimeSubscription<PresenceEvent>(user?.tenantId ? `/topic/tenant.${user.tenantId}.presence` : null, onPresenceEvent)

  return query
}
