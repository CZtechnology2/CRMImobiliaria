import { api } from '@/services/api'
import type { AiSummary, AiSummaryPeriod } from '@/types/ai'
import type { DashboardCharts, DashboardSummary, MonthlyGoal, SetGoalPayload } from '@/types/dashboard'

export async function fetchDashboardSummary(): Promise<DashboardSummary> {
  const { data } = await api.get<DashboardSummary>('/dashboard/summary')
  return data
}

export async function fetchDashboardCharts(days: number): Promise<DashboardCharts> {
  const { data } = await api.get<DashboardCharts>('/dashboard/charts', { params: { days } })
  return data
}

export async function setMonthlyGoal(payload: SetGoalPayload): Promise<MonthlyGoal> {
  const { data } = await api.put<MonthlyGoal>('/dashboard/goal', payload)
  return data
}

export async function fetchAiSummary(period: AiSummaryPeriod): Promise<AiSummary> {
  const { data } = await api.get<AiSummary>('/dashboard/ai/summary', { params: { period } })
  return data
}
