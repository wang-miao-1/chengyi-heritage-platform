import http from '@/api/http'
import type { PageResult } from '@/api/notification'

interface ApiResult<T> { code: number; message: string; data: T }
export type ReportTargetType = 'ARCHIVE' | 'WORK' | 'COURSE' | 'POST'
export type ReportStatus = 'PENDING' | 'RESOLVED' | 'REJECTED'
export interface ContentReport {
  id: number
  reporterId: number
  targetType: ReportTargetType
  targetId: number
  reason: string
  description: string | null
  status: ReportStatus
  handleRemark: string | null
  handledBy: number | null
  handledAt: string | null
  createdAt: string
}

export async function createContentReport(payload: {
  targetType: ReportTargetType
  targetId: number
  reason: string
  description?: string
}) {
  const { data } = await http.post<ApiResult<ContentReport>>('/reports', payload)
  return data.data
}

export async function fetchMyReports(page = 1, size = 20) {
  const { data } = await http.get<ApiResult<PageResult<ContentReport>>>('/reports/mine', { params: { page, size } })
  return data.data
}

export async function fetchAdminReports(params: {
  status?: string
  targetType?: string
  targetId?: number
  page?: number
  size?: number
}) {
  const { data } = await http.get<ApiResult<PageResult<ContentReport>>>('/admin/reports', { params })
  return data.data
}

export async function handleContentReport(id: number, payload: { status: 'RESOLVED' | 'REJECTED'; remark: string }) {
  const { data } = await http.put<ApiResult<ContentReport>>(`/admin/reports/${id}/handle`, payload)
  return data.data
}
