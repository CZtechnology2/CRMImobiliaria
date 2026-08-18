import { api } from '@/services/api'
import type { AppointmentFilters, AppointmentPayload, AppointmentRecord } from '@/types/appointment'

export async function fetchAppointments(filters: AppointmentFilters = {}): Promise<AppointmentRecord[]> {
  const { data } = await api.get<AppointmentRecord[]>('/appointments', { params: filters })
  return data
}

export async function createAppointment(payload: AppointmentPayload): Promise<AppointmentRecord> {
  const { data } = await api.post<AppointmentRecord>('/appointments', payload)
  return data
}

export async function updateAppointment(id: string, payload: AppointmentPayload): Promise<AppointmentRecord> {
  const { data } = await api.put<AppointmentRecord>(`/appointments/${id}`, payload)
  return data
}

export async function completeAppointment(id: string, outcome: string): Promise<AppointmentRecord> {
  const { data } = await api.post<AppointmentRecord>(`/appointments/${id}/complete`, { outcome })
  return data
}

export async function cancelAppointment(id: string): Promise<AppointmentRecord> {
  const { data } = await api.post<AppointmentRecord>(`/appointments/${id}/cancel`)
  return data
}

export async function deleteAppointment(id: string): Promise<void> {
  await api.delete(`/appointments/${id}`)
}
