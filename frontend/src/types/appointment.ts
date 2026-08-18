import type { EntityRef } from '@/types/lead'

export type AppointmentType = 'VISITA' | 'LIGACAO' | 'REUNIAO' | 'PROPOSTA' | 'OUTRO'
export type AppointmentStatus = 'SCHEDULED' | 'COMPLETED' | 'CANCELED'

export const APPOINTMENT_TYPE_LABELS: Record<AppointmentType, string> = {
  VISITA: 'Visita',
  LIGACAO: 'Ligação',
  REUNIAO: 'Reunião',
  PROPOSTA: 'Proposta',
  OUTRO: 'Outro',
}

export const APPOINTMENT_STATUS_LABELS: Record<AppointmentStatus, string> = {
  SCHEDULED: 'Agendado',
  COMPLETED: 'Concluído',
  CANCELED: 'Cancelado',
}

export interface AppointmentRecord {
  id: string
  type: AppointmentType
  title: string
  description: string | null
  startAt: string
  endAt: string | null
  location: string | null
  lead: EntityRef | null
  client: EntityRef | null
  property: EntityRef | null
  responsible: EntityRef
  status: AppointmentStatus
  reminderMinutesBefore: number | null
  reminderSentAt: string | null
  outcome: string | null
  createdAt: string
  updatedAt: string
}

export interface AppointmentPayload {
  type: AppointmentType
  title: string
  description?: string
  startAt: string
  endAt?: string
  location?: string
  leadId?: string
  clientId?: string
  propertyId?: string
  responsibleUserId?: string
  reminderMinutesBefore?: number
}

export interface AppointmentFilters {
  from?: string
  to?: string
  responsibleUserId?: string
  leadId?: string
  status?: AppointmentStatus
}
