import http from './http'
import type { PageResult, Work } from './work'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface AdminStats {
  userCount: number
  workCount: number
  approvedCount: number
  pendingCount: number
  aiTaskCount: number
  aiSuccessCount: number
}

// 后台看板统计
export async function fetchAdminStats() {
  const { data } = await http.get<ApiResult<AdminStats>>('/admin/stats')
  return data.data
}

// 后台作品列表：status 为空表示全部
export async function fetchAdminWorks(params: { status?: string; page?: number; size?: number }) {
  const { data } = await http.get<ApiResult<PageResult<Work>>>('/admin/works', { params })
  return data.data
}

// 审核作品
export async function auditWork(id: number, approved: boolean, remark?: string) {
  const { data } = await http.put<ApiResult<Work>>(`/admin/works/${id}/audit`, { approved, remark })
  return data.data
}

export interface AdminAiTask {
  id: number
  userId: number
  workId: number | null
  taskType: 'REVIEW' | 'RECOGNIZE' | 'BREAKDOWN' | 'GENERATE' | 'TTS'
  status: string
  provider: string | null
  model: string | null
  errorMsg: string | null
  durationMs: number | null
  tokens: number | null
  retryCount: number | null
  quotaState: 'RESERVED' | 'CONSUMED' | 'RELEASED' | null
  createdAt: string
  finishedAt: string | null
}

export interface AiQuota {
  dailyQuota: number
  defaultDailyQuota: number
}

// 后台 AI 调用日志
export async function fetchAdminAiTasks(params: {
  userId?: number
  taskType?: string
  status?: string
  page?: number
  size?: number
}) {
  const { data } = await http.get<ApiResult<PageResult<AdminAiTask>>>('/admin/ai/tasks', { params })
  return data.data
}

export async function fetchAdminAiQuota() {
  const { data } = await http.get<ApiResult<AiQuota>>('/admin/ai/quota')
  return data.data
}

export async function updateAdminAiQuota(dailyQuota: number) {
  const { data } = await http.put<ApiResult<AiQuota>>('/admin/ai/quota', { dailyQuota })
  return data.data
}

export interface AdminUser {
  id: number
  phone: string
  nickname: string | null
  role: 'MASTER' | 'LEARNER' | 'ADMIN'
  status: 'ACTIVE' | 'INACTIVE'
  createdAt: string
}

export async function fetchAdminUsers(params: { page: number; size: number }) {
  const { data } = await http.get<ApiResult<PageResult<AdminUser>>>('/admin/users', { params })
  return data.data
}

export async function updateAdminUserRole(id: number, role: AdminUser['role']) {
  await http.put<ApiResult<void>>(`/admin/users/${id}/role`, { role })
}

export async function updateAdminUserStatus(id: number, status: AdminUser['status']) {
  await http.put<ApiResult<void>>(`/admin/users/${id}/status`, { status })
}
