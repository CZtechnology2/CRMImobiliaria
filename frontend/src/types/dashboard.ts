export interface MonthlyGoal {
  yearMonth: string
  targetWonCount: number
  currentWonCount: number
}

export interface DashboardSummary {
  leadsToday: number
  leadsLast7Days: number
  conversionRatePercent: number
  avgResponseTimeMinutes: number | null
  leadsWaiting: number
  agentsAvailable: number
  agentsUnavailable: number
  agentsOnline: number
  totalProperties: number
  propertiesAvailable: number
  monthlyGoal: MonthlyGoal
}

export interface NamedCount {
  key: string
  count: number
}

export interface FunnelStageCount {
  stageId: string
  stageName: string
  position: number
  count: number
}

export interface AgentPerformance {
  userId: string
  userName: string
  assigned: number
  won: number
  lost: number
  conversionRatePercent: number | null
  avgResponseMinutes: number | null
}

export interface HeatmapCell {
  dayOfWeek: number
  hour: number
  count: number
}

export interface DashboardCharts {
  leadsBySource: NamedCount[]
  leadsByStatus: NamedCount[]
  funnel: FunnelStageCount[]
  agentPerformance: AgentPerformance[]
  ranking: AgentPerformance[]
  heatmap: HeatmapCell[]
}

export interface SetGoalPayload {
  yearMonth?: string
  targetWonCount: number
}
