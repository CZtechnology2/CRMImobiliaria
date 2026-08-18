import { api } from '@/services/api'
import type { AutomationExecution, AutomationFlow, AutomationFlowPayload } from '@/types/automation'

export async function fetchAutomationFlows(): Promise<AutomationFlow[]> {
  const { data } = await api.get<AutomationFlow[]>('/automations')
  return data
}

export async function fetchAutomationFlow(id: string): Promise<AutomationFlow> {
  const { data } = await api.get<AutomationFlow>(`/automations/${id}`)
  return data
}

export async function createAutomationFlow(payload: AutomationFlowPayload): Promise<AutomationFlow> {
  const { data } = await api.post<AutomationFlow>('/automations', payload)
  return data
}

export async function updateAutomationFlow(id: string, payload: AutomationFlowPayload): Promise<AutomationFlow> {
  const { data } = await api.put<AutomationFlow>(`/automations/${id}`, payload)
  return data
}

export async function deleteAutomationFlow(id: string): Promise<void> {
  await api.delete(`/automations/${id}`)
}

export async function activateAutomationFlow(id: string): Promise<AutomationFlow> {
  const { data } = await api.post<AutomationFlow>(`/automations/${id}/activate`)
  return data
}

export async function deactivateAutomationFlow(id: string): Promise<AutomationFlow> {
  const { data } = await api.post<AutomationFlow>(`/automations/${id}/deactivate`)
  return data
}

export async function fetchAutomationExecutions(flowId: string): Promise<AutomationExecution[]> {
  const { data } = await api.get<AutomationExecution[]>(`/automations/${flowId}/executions`)
  return data
}
