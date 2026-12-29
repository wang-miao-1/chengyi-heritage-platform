import http from '@/api/http'

interface ApiResult<T> { code: number; message: string; data: T }
export interface PageResult<T> { records: T[]; total: number; page: number; size: number }
export interface NotificationItem {
  id: number
  type: 'SYSTEM' | 'AUDIT' | 'BOOKING' | 'COMMENT' | 'MASTER_REVIEW' | 'REPORT'
  title: string
  content: string
  targetType: string | null
  targetId: number | null
  readAt: string | null
  createdAt: string
}

export async function fetchNotifications(page = 1, size = 20) {
  const { data } = await http.get<ApiResult<PageResult<NotificationItem>>>('/notifications', { params: { page, size } })
  return data.data
}

export async function fetchUnreadNotificationCount() {
  const { data } = await http.get<ApiResult<{ unreadCount: number }>>('/notifications/unread-count')
  return data.data.unreadCount
}

export async function markNotificationRead(id: number) {
  const { data } = await http.put<ApiResult<NotificationItem>>(`/notifications/${id}/read`)
  return data.data
}

export async function markAllNotificationsRead() {
  await http.put<ApiResult<null>>('/notifications/read-all')
}
