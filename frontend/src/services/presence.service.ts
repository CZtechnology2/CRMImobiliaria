import { api } from '@/services/api'
import type { PresenceSnapshot } from '@/types/presence'

export async function fetchOnlinePresence(): Promise<PresenceSnapshot> {
  const { data } = await api.get<PresenceSnapshot>('/presence/online')
  return data
}
