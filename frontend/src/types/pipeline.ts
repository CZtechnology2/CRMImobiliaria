import type { EntityRef, LeadRecord, LeadSource } from '@/types/lead'
import type { PropertyType } from '@/types/property'

export interface PipelineStage {
  id: string
  name: string
  position: number
  color: string
  isDefault: boolean
  isWon: boolean
  isLost: boolean
}

export interface PipelineStagePayload {
  name: string
  color?: string
  isDefault?: boolean
  isWon?: boolean
  isLost?: boolean
}

export interface PipelineColumn {
  stageId: string
  name: string
  position: number
  color: string
  isDefault: boolean
  isWon: boolean
  isLost: boolean
  leads: LeadRecord[]
}

export interface PipelineBoard {
  columns: PipelineColumn[]
}

export type DistributionStrategy = 'ROUND_ROBIN' | 'LEAST_LEADS' | 'HIGHEST_CONVERSION' | 'FAVORITE_AGENT'

export const DISTRIBUTION_STRATEGY_LABELS: Record<DistributionStrategy, string> = {
  ROUND_ROBIN: 'Round robin (menos tempo sem receber)',
  LEAST_LEADS: 'Menor quantidade de leads em aberto',
  HIGHEST_CONVERSION: 'Maior taxa de conversão',
  FAVORITE_AGENT: 'Corretor favorito do cliente',
}

export interface DistributionRule {
  id: string
  name: string
  strategy: DistributionStrategy
  priority: number
  active: boolean
  requireCityMatch: boolean
  requireAvailability: boolean
  sourceFilter: LeadSource | null
  propertyTypeFilter: PropertyType | null
  agents: EntityRef[]
}

export interface DistributionRulePayload {
  name: string
  strategy: DistributionStrategy
  active?: boolean
  requireCityMatch?: boolean
  requireAvailability?: boolean
  sourceFilter?: LeadSource
  propertyTypeFilter?: PropertyType
  agentIds?: string[]
}
