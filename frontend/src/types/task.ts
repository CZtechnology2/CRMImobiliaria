import type { EntityRef } from '@/types/lead'

export type TaskStatus = 'PENDING' | 'DONE'

export const TASK_STATUS_LABELS: Record<TaskStatus, string> = {
  PENDING: 'Pendente',
  DONE: 'Concluída',
}

export interface ChecklistItemRecord {
  id: string
  text: string
  done: boolean
  position: number
}

export interface TaskRecord {
  id: string
  title: string
  description: string | null
  dueAt: string | null
  status: TaskStatus
  assignedTo: EntityRef
  lead: EntityRef | null
  completedAt: string | null
  checklist: ChecklistItemRecord[]
  createdAt: string
  updatedAt: string
}

export interface TaskPayload {
  title: string
  description?: string
  dueAt?: string
  assignedUserId?: string
  leadId?: string
  checklistItems?: string[]
}

export interface TaskFilters {
  assignedUserId?: string
  status?: TaskStatus
  leadId?: string
}
