import { api } from '@/services/api'
import type {
  DistributionRule,
  DistributionRulePayload,
  PipelineBoard,
  PipelineStage,
  PipelineStagePayload,
} from '@/types/pipeline'

export async function fetchPipelineBoard(): Promise<PipelineBoard> {
  const { data } = await api.get<PipelineBoard>('/pipeline/board')
  return data
}

export async function fetchPipelineStages(): Promise<PipelineStage[]> {
  const { data } = await api.get<PipelineStage[]>('/pipeline/stages')
  return data
}

export async function createPipelineStage(payload: PipelineStagePayload): Promise<PipelineStage> {
  const { data } = await api.post<PipelineStage>('/pipeline/stages', payload)
  return data
}

export async function updatePipelineStage(id: string, payload: PipelineStagePayload): Promise<PipelineStage> {
  const { data } = await api.put<PipelineStage>(`/pipeline/stages/${id}`, payload)
  return data
}

export async function reorderPipelineStages(orderedIds: string[]): Promise<void> {
  await api.put('/pipeline/stages/reorder', { orderedIds })
}

export async function deletePipelineStage(id: string, targetStageId: string): Promise<void> {
  await api.delete(`/pipeline/stages/${id}`, { params: { targetStageId } })
}

export async function fetchDistributionRules(): Promise<DistributionRule[]> {
  const { data } = await api.get<DistributionRule[]>('/pipeline/distribution-rules')
  return data
}

export async function createDistributionRule(payload: DistributionRulePayload): Promise<DistributionRule> {
  const { data } = await api.post<DistributionRule>('/pipeline/distribution-rules', payload)
  return data
}

export async function updateDistributionRule(id: string, payload: DistributionRulePayload): Promise<DistributionRule> {
  const { data } = await api.put<DistributionRule>(`/pipeline/distribution-rules/${id}`, payload)
  return data
}

export async function reorderDistributionRules(orderedIds: string[]): Promise<void> {
  await api.put('/pipeline/distribution-rules/reorder', { orderedIds })
}

export async function deleteDistributionRule(id: string): Promise<void> {
  await api.delete(`/pipeline/distribution-rules/${id}`)
}
