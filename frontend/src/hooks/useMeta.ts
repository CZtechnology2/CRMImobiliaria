import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  connectMetaInstance,
  disconnectMetaInstance,
  fetchMetaInstances,
  setMetaInstanceAiAgentEnabled,
} from '@/services/meta.service'

const META_INSTANCES_KEY = ['meta', 'instances']

export function useMetaInstances() {
  return useQuery({ queryKey: META_INSTANCES_KEY, queryFn: fetchMetaInstances, refetchInterval: 8000 })
}

export function useConnectMetaInstance() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: connectMetaInstance,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: META_INSTANCES_KEY }),
  })
}

export function useSetMetaInstanceAiAgentEnabled() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, enabled }: { id: string; enabled: boolean }) => setMetaInstanceAiAgentEnabled(id, enabled),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: META_INSTANCES_KEY }),
  })
}

export function useDisconnectMetaInstance() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: disconnectMetaInstance,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: META_INSTANCES_KEY }),
  })
}
