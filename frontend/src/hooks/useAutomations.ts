import { useCallback } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useRealtimeSubscription } from '@/hooks/useRealtime'
import {
  activateAutomationFlow,
  createAutomationFlow,
  deactivateAutomationFlow,
  deleteAutomationFlow,
  fetchAutomationExecutions,
  fetchAutomationFlow,
  fetchAutomationFlows,
  updateAutomationFlow,
} from '@/services/automation.service'
import { useAuth } from '@/store/auth-store'
import type { AutomationFlowPayload } from '@/types/automation'

const FLOWS_QUERY_KEY = ['automations', 'flows']
const flowQueryKey = (id: string) => ['automations', 'flows', id]
const executionsQueryKey = (flowId: string) => ['automations', 'flows', flowId, 'executions']

export function useAutomationFlows() {
  return useQuery({ queryKey: FLOWS_QUERY_KEY, queryFn: fetchAutomationFlows })
}

export function useAutomationFlow(id: string | undefined) {
  return useQuery({
    queryKey: flowQueryKey(id ?? ''),
    queryFn: () => fetchAutomationFlow(id as string),
    enabled: !!id,
  })
}

function useInvalidateAutomations(id?: string) {
  const queryClient = useQueryClient()
  return () => {
    queryClient.invalidateQueries({ queryKey: FLOWS_QUERY_KEY })
    if (id) queryClient.invalidateQueries({ queryKey: flowQueryKey(id) })
  }
}

export function useCreateAutomationFlow() {
  const invalidate = useInvalidateAutomations()
  return useMutation({ mutationFn: createAutomationFlow, onSuccess: invalidate })
}

export function useUpdateAutomationFlow(id: string) {
  const invalidate = useInvalidateAutomations(id)
  return useMutation({
    mutationFn: (payload: AutomationFlowPayload) => updateAutomationFlow(id, payload),
    onSuccess: invalidate,
  })
}

export function useDeleteAutomationFlow() {
  const invalidate = useInvalidateAutomations()
  return useMutation({ mutationFn: deleteAutomationFlow, onSuccess: invalidate })
}

export function useActivateAutomationFlow(id: string) {
  const invalidate = useInvalidateAutomations(id)
  return useMutation({ mutationFn: () => activateAutomationFlow(id), onSuccess: invalidate })
}

export function useDeactivateAutomationFlow(id: string) {
  const invalidate = useInvalidateAutomations(id)
  return useMutation({ mutationFn: () => deactivateAutomationFlow(id), onSuccess: invalidate })
}

export function useAutomationExecutions(flowId: string | undefined) {
  return useQuery({
    queryKey: executionsQueryKey(flowId ?? ''),
    queryFn: () => fetchAutomationExecutions(flowId as string),
    enabled: !!flowId,
    refetchInterval: (query) => (query.state.data?.some((e) => e.status === 'RUNNING' || e.status === 'WAITING') ? 3000 : false),
  })
}

/** Mantém o log de execução ao vivo: qualquer transição de status desse flow no tenant invalida a lista (mesmo padrão de usePipelineRealtime). */
export function useAutomationExecutionsRealtime(flowId: string | undefined) {
  const { user } = useAuth()
  const queryClient = useQueryClient()
  const onEvent = useCallback(() => {
    if (flowId) queryClient.invalidateQueries({ queryKey: executionsQueryKey(flowId) })
  }, [flowId, queryClient])

  useRealtimeSubscription(user?.tenantId && flowId ? `/topic/tenant.${user.tenantId}.automation` : null, onEvent)
}
