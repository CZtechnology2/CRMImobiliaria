export type NotificationType = 'APPOINTMENT_REMINDER' | 'FOLLOWUP_DUE'

export interface NotificationRecord {
  id: string
  type: NotificationType
  title: string
  message: string
  leadId: string | null
  appointmentId: string | null
  read: boolean
  createdAt: string
}
