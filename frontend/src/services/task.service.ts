import { api } from '@/services/api'
import type { TaskFilters, TaskPayload, TaskRecord } from '@/types/task'

export async function fetchTasks(filters: TaskFilters = {}): Promise<TaskRecord[]> {
  const { data } = await api.get<TaskRecord[]>('/tasks', { params: filters })
  return data
}

export async function createTask(payload: TaskPayload): Promise<TaskRecord> {
  const { data } = await api.post<TaskRecord>('/tasks', payload)
  return data
}

export async function updateTask(id: string, payload: TaskPayload): Promise<TaskRecord> {
  const { data } = await api.put<TaskRecord>(`/tasks/${id}`, payload)
  return data
}

export async function toggleChecklistItem(taskId: string, itemId: string): Promise<TaskRecord> {
  const { data } = await api.post<TaskRecord>(`/tasks/${taskId}/checklist/${itemId}/toggle`)
  return data
}

export async function completeTask(id: string): Promise<TaskRecord> {
  const { data } = await api.post<TaskRecord>(`/tasks/${id}/complete`)
  return data
}

export async function deleteTask(id: string): Promise<void> {
  await api.delete(`/tasks/${id}`)
}
