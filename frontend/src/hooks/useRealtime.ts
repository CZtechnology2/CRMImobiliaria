import { useEffect } from 'react'
import { subscribeRealtime } from '@/lib/realtimeClient'

/** Assina um destino STOMP enquanto o componente está montado. `onMessage` deve ser estável (useCallback) para não reinscrever a cada render. */
export function useRealtimeSubscription<T = unknown>(destination: string | null | undefined, onMessage: (payload: T) => void) {
  useEffect(() => {
    if (!destination) return undefined
    return subscribeRealtime<T>(destination, onMessage)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [destination, onMessage])
}
