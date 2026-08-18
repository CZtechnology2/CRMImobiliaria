import { useCallback } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useRealtimeSubscription } from '@/hooks/useRealtime'
import { assignLead, distributeLead, moveLeadStage } from '@/services/lead.service'
import { useAuth } from '@/store/auth-store'
import {
  createDistributionRule,
  createPipelineStage,
  deleteDistributionRule,
  deletePipelineStage,
  fetchDistributionRules,
  fetchPipelineBoard,
  fetchPipelineStages,
  reorderDistributionRules,
  reorderPipelineStages,
  updateDistributionRule,
  updatePipelineStage,
} from '@/services/pipeline.service'
import type { DistributionRulePayload, PipelineBoard, PipelineStagePayload } from '@/types/pipeline'

const BOARD_QUERY_KEY = ['pipeline', 'board']
const STAGES_QUERY_KEY = ['pipeline', 'stages']
const RULES_QUERY_KEY = ['pipeline', 'distribution-rules']

export function usePipelineBoard() {
  return useQuery({ queryKey: BOARD_QUERY_KEY, queryFn: fetchPipelineBoard })
}

export function usePipelineStages() {
  return useQuery({ queryKey: STAGES_QUERY_KEY, queryFn: fetchPipelineStages })
}

function useInvalidatePipeline() {
  const queryClient = useQueryClient()
  return () => {
    queryClient.invalidateQueries({ queryKey: BOARD_QUERY_KEY })
    queryClient.invalidateQueries({ queryKey: STAGES_QUERY_KEY })
    queryClient.invalidateQueries({ queryKey: ['leads'] })
  }
}

export function useCreatePipelineStage() {
  const invalidate = useInvalidatePipeline()
  return useMutation({ mutationFn: createPipelineStage, onSuccess: invalidate })
}

export function useUpdatePipelineStage() {
  const invalidate = useInvalidatePipeline()
  return useMutation({
    mutationFn: ({ id, payload }: { id: string; payload: PipelineStagePayload }) => updatePipelineStage(id, payload),
    onSuccess: invalidate,
  })
}

export function useReorderPipelineStages() {
  const invalidate = useInvalidatePipeline()
  return useMutation({ mutationFn: reorderPipelineStages, onSuccess: invalidate })
}

export function useDeletePipelineStage() {
  const invalidate = useInvalidatePipeline()
  return useMutation({
    mutationFn: ({ id, targetStageId }: { id: string; targetStageId: string }) => deletePipelineStage(id, targetStageId),
    onSuccess: invalidate,
  })
}

export function useDistributionRules() {
  return useQuery({ queryKey: RULES_QUERY_KEY, queryFn: fetchDistributionRules })
}

function useInvalidateRules() {
  const queryClient = useQueryClient()
  return () => queryClient.invalidateQueries({ queryKey: RULES_QUERY_KEY })
}

export function useCreateDistributionRule() {
  const invalidate = useInvalidateRules()
  return useMutation({ mutationFn: createDistributionRule, onSuccess: invalidate })
}

export function useUpdateDistributionRule() {
  const invalidate = useInvalidateRules()
  return useMutation({
    mutationFn: ({ id, payload }: { id: string; payload: DistributionRulePayload }) => updateDistributionRule(id, payload),
    onSuccess: invalidate,
  })
}

export function useReorderDistributionRules() {
  const invalidate = useInvalidateRules()
  return useMutation({ mutationFn: reorderDistributionRules, onSuccess: invalidate })
}

export function useDeleteDistributionRule() {
  const invalidate = useInvalidateRules()
  return useMutation({ mutationFn: deleteDistributionRule, onSuccess: invalidate })
}

export function useMoveLeadStage() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ leadId, stageId, position }: { leadId: string; stageId: string; position: number }) =>
      moveLeadStage(leadId, stageId, position),
    onMutate: async ({ leadId, stageId, position }) => {
      await queryClient.cancelQueries({ queryKey: BOARD_QUERY_KEY })
      const previous = queryClient.getQueryData<PipelineBoard>(BOARD_QUERY_KEY)
      if (previous) {
        let movedLead = null
        const withoutLead = previous.columns.map((column) => {
          const found = column.leads.find((lead) => lead.id === leadId)
          if (found) movedLead = found
          return { ...column, leads: column.leads.filter((lead) => lead.id !== leadId) }
        })
        if (movedLead) {
          const next = withoutLead.map((column) => {
            if (column.stageId !== stageId) return column
            const leads = [...column.leads]
            leads.splice(position, 0, { ...movedLead!, pipelineStageId: stageId, stagePosition: position })
            return { ...column, leads }
          })
          queryClient.setQueryData<PipelineBoard>(BOARD_QUERY_KEY, { columns: next })
        }
      }
      return { previous }
    },
    onError: (_err, _vars, context) => {
      if (context?.previous) queryClient.setQueryData(BOARD_QUERY_KEY, context.previous)
    },
    onSettled: () => {
      queryClient.invalidateQueries({ queryKey: BOARD_QUERY_KEY })
      queryClient.invalidateQueries({ queryKey: ['leads'] })
    },
  })
}

export function useAssignLead() {
  const invalidate = useInvalidatePipeline()
  return useMutation({
    mutationFn: ({ leadId, userId }: { leadId: string; userId: string }) => assignLead(leadId, userId),
    onSuccess: invalidate,
  })
}

export function useDistributeLead() {
  const invalidate = useInvalidatePipeline()
  return useMutation({ mutationFn: distributeLead, onSuccess: invalidate })
}

/** Mantém o quadro Kanban ao vivo entre todos que o têm aberto: qualquer lead criado/movido/atribuído no tenant reflete sem F5. */
export function usePipelineRealtime() {
  const { user } = useAuth()
  const invalidate = useInvalidatePipeline()
  const onPipelineEvent = useCallback(() => invalidate(), [invalidate])

  useRealtimeSubscription(user?.tenantId ? `/topic/tenant.${user.tenantId}.pipeline` : null, onPipelineEvent)
}
