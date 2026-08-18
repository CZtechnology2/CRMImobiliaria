import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { fetchAiSummary, fetchDashboardCharts, fetchDashboardSummary, setMonthlyGoal } from '@/services/dashboard.service'
import type { AiSummaryPeriod } from '@/types/ai'
import type { SetGoalPayload } from '@/types/dashboard'

export function useDashboardSummary() {
  return useQuery({ queryKey: ['dashboard', 'summary'], queryFn: fetchDashboardSummary })
}

export function useDashboardCharts(days: number) {
  return useQuery({ queryKey: ['dashboard', 'charts', days], queryFn: () => fetchDashboardCharts(days) })
}

export function useAiSummary(period: AiSummaryPeriod) {
  return useQuery({ queryKey: ['dashboard', 'ai-summary', period], queryFn: () => fetchAiSummary(period) })
}

export function useSetMonthlyGoal() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (payload: SetGoalPayload) => setMonthlyGoal(payload),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['dashboard', 'summary'] }),
  })
}
