import http from '@/api/http'
import type { PageResult } from '@/api/notification'

interface ApiResult<T> { code: number; message: string; data: T }

export type AppealTargetType = 'WORK' | 'COURSE' | 'ARCHIVE'
export type AppealStatus = 'PENDING' | 'ACCEPTED' | 'REJECTED'

export interface ContentAppeal {
  id: number
  targetType: AppealTargetType
  targetId: number
  targetTitle: string | null
  currentTargetStatus: string | null
  appellantId: number
  appellantNickname: string | null
  appellantAvatarUrl: string | null
  reason: string
  evidenceUrls: string[]
  status: AppealStatus
  handleRemark: string | null
  handledBy: number | null
  handlerNickname: string | null
  handledAt: string | null
  createdAt: string
}

export interface CreateContentAppealPayload {
  targetType: AppealTargetType
  targetId: number
  reason: string
  evidenceUrls: string[]
}

export async function createContentAppeal(payload: CreateContentAppealPayload) {
  const { data } = await http.post<ApiResult<ContentAppeal>>('/appeals', payload)
  return data.data
}

export async function fetchMyAppeals(page = 1, size = 20) {
  const { data } = await http.get<ApiResult<PageResult<ContentAppeal>>>('/appeals/mine', {
    params: { page, size },
  })
  return data.data
}

export async function fetchAdminAppeals(params: {
  status?: AppealStatus
  targetType?: AppealTargetType
  page?: number
  size?: number
}) {
  const { data } = await http.get<ApiResult<PageResult<ContentAppeal>>>('/admin/appeals', { params })
  return data.data
}

export async function handleContentAppeal(
  id: number,
  payload: { status: 'ACCEPTED' | 'REJECTED'; remark: string },
) {
  const { data } = await http.put<ApiResult<ContentAppeal>>(`/admin/appeals/${id}/handle`, payload)
  return data.data
}

/** 仅返回可安全打开的 HTTP(S) 地址或站内绝对路径，其他输入一律拒绝。 */
export function safeEvidenceUrl(value: string): string | null {
  const url = value.trim()
  if (!url || url.length > 1000 || /[\u0000-\u001f\u007f]/.test(url)) return null

  try {
    if (url.startsWith('/')) {
      if (url.startsWith('//')) return null
      const parsed = new URL(url, 'https://appeal.local')
      if (parsed.origin !== 'https://appeal.local') return null
      return `${parsed.pathname}${parsed.search}${parsed.hash}`
    }

    if (!/^https?:\/\//i.test(url)) return null
    const parsed = new URL(url)
    if ((parsed.protocol !== 'http:' && parsed.protocol !== 'https:')
      || !parsed.hostname || parsed.username || parsed.password) return null
    return parsed.href
  } catch {
    return null
  }
}
