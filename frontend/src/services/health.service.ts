import { api } from '@/services/api'

export interface HealthStatus {
  status: string
  service: string
  timestamp: string
}

export async function fetchHealth(): Promise<HealthStatus> {
  const { data } = await api.get<HealthStatus>('/health')
  return data
}
