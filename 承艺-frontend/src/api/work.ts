import http from './http'
import type { PublicAuthor } from './archive'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface PageResult<T> {
  records: T[]
  total: number
  page: number
  size: number
}

export type WorkTag = 'MASTER_ORIGINAL' | 'AI_INNOVATION' | 'LEARNER_PRACTICE'

export interface Work {
  id: number
  ownerId: number
  archiveId: number | null
  archiveName: string | null
  archiveHistory: string | null
  courseId: number | null
  courseTitle: string | null
  chapterId: number | null
  chapterTitle: string | null
  title: string
  imageUrl: string
  aiScore: number | null
  aiAdvice: string | null
  status: 'PENDING' | 'APPROVED' | 'REJECTED'
  auditRemark: string | null
  likeCount: number
  viewCount: number
  createdAt: string
  tag: WorkTag | null
  description: string | null
  craftStory: string | null
  coverUrl: string | null
  reviewedAt: string | null
  updatedAt: string | null
  author: PublicAuthor | null
}

export interface UploadedFile {
  id: number
  url: string
  mime: string
  size: number
}

export async function uploadFile(file: File) {
  const form = new FormData()
  form.append('file', file)
  const { data } = await http.post<ApiResult<UploadedFile>>('/files', form)
  return data.data
}

export async function createWork(payload: {
  title: string
  fileId: number
  archiveId?: number
  courseId?: number
  chapterId?: number
  tag?: WorkTag
  description?: string
  craftStory?: string
}) {
  const { data } = await http.post<ApiResult<Work>>('/works', payload)
  return data.data
}

export async function fetchGallery(params: {
  page?: number
  size?: number
  archiveId?: number
  tag?: WorkTag
  keyword?: string
}) {
  const { data } = await http.get<ApiResult<PageResult<Work>>>('/works', { params })
  return data.data
}

/** 各公开作品标签的实际数量，用于隐藏零结果筛选项。 */
export async function fetchWorkTagCounts() {
  const { data } = await http.get<ApiResult<Record<string, number>>>('/works/tag-counts')
  return data.data
}

export async function fetchMyWorks(params: { page?: number; size?: number }) {
  const { data } = await http.get<ApiResult<PageResult<Work>>>('/works/mine', { params })
  return data.data
}

export async function fetchWork(id: number | string) {
  const { data } = await http.get<ApiResult<Work>>(`/works/${id}`)
  return data.data
}
