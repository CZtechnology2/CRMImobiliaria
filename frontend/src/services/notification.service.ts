import { api } from '@/services/api'
import type { NotificationRecord } from '@/types/notification'

export async function fetchNotifications(): Promise<NotificationRecord[]> {
  const { data } = await api.get<NotificationRecord[]>('/notifications')
  return data
}

export async function fetchUnreadCount(): Promise<number> {
  const { data } = await api.get<{ count: number }>('/notifications/unread-count')
  return data.count
}

export async function markNotificationRead(id: string): Promise<void> {
  await api.post(`/notifications/${id}/read`)
}

export async function markAllNotificationsRead(): Promise<void> {
  await api.post('/notifications/read-all')
}
