import http from './http'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface PublicAuthor {
  id: number
  nickname: string
  avatarUrl: string | null
  bio: string | null
  role: string
}

export interface ArchiveStep {
  seq: number
  title: string
  content: string | null
  startSeconds: number | null
  endSeconds: number | null
  mediaFileId: number | null
  mediaUrl: string | null
}

export interface ArchiveVideoClip {
  title: string
  url: string
  startSeconds: number | null
  endSeconds: number | null
  sort: number
}

export interface Archive {
  id: number
  name: string
  craftType: string
  categoryId: number | null
  categoryName: string | null
  intro: string | null
  richContent: string | null
  history: string | null
  toolsMaterial: string | null
  region: string | null
  heritageLevel: string | null
  coverUrl: string | null
  coverVideoUrl: string | null
  galleryUrls: string[]
  videoClips: ArchiveVideoClip[]
  tags: string[]
  masterId: number | null
  master: PublicAuthor | null
  status: string
  reviewRemark: string | null
  viewCount: number
  createdBy: number | null
  createdAt: string | null
  updatedAt: string | null
  steps: ArchiveStep[] | null
}

export interface PageResult<T> {
  records: T[]
  total: number
  page: number
  size: number
}

export interface ArchiveQuery {
  page?: number
  size?: number
  craftType?: string
  keyword?: string
  categoryId?: number
  tag?: string
  region?: string
  masterId?: number
  sort?: 'latest' | 'hot' | 'views' | 'name'
}

export async function fetchArchives(params: ArchiveQuery) {
  const { data } = await http.get<ApiResult<PageResult<Archive>>>('/archives', { params })
  return data.data
}

export async function fetchArchive(id: number | string) {
  const { data } = await http.get<ApiResult<Archive>>(`/archives/${id}`)
  return data.data
}

export async function fetchRelatedArchives(id: number | string, limit = 6) {
  const { data } = await http.get<ApiResult<Archive[]>>(`/archives/${id}/related`, { params: { limit } })
  return data.data
}

export interface ArchivePayload {
  name: string
  craftType: string
  categoryId: number
  intro: string
  richContent?: string
  history?: string
  toolsMaterial?: string
  region?: string
  heritageLevel?: string
  coverUrl?: string
  coverVideoUrl?: string
  galleryUrls: string[]
  videoClips: NonNullable<Archive['videoClips']>
  tags: string[]
  masterId?: number
  steps: NonNullable<Archive['steps']>
}

export interface ArchiveTag {
  id: number
  name: string
}

export interface ArchiveCategory {
  id: number
  parentId: number | null
  name: string
  level: number
  children: ArchiveCategory[]
}

export async function fetchMyArchives(params: { status?: string; page: number; size: number }) {
  const { data } = await http.get<ApiResult<PageResult<Archive>>>('/archives/mine', { params })
  return data.data
}

export async function createArchive(payload: ArchivePayload) {
  const { data } = await http.post<ApiResult<Archive>>('/archives', payload)
  return data.data
}

export async function updateArchive(id: number, payload: ArchivePayload) {
  const { data } = await http.put<ApiResult<Archive>>(`/archives/${id}`, payload)
  return data.data
}

export async function submitArchive(id: number) {
  const { data } = await http.post<ApiResult<Archive>>(`/archives/${id}/submit`)
  return data.data
}

export async function deleteArchive(id: number) {
  await http.delete<ApiResult<void>>(`/archives/${id}`)
}

export async function fetchArchiveTags() {
  const { data } = await http.get<ApiResult<ArchiveTag[]>>('/tags')
  return data.data
}

/** 已发布档案实际使用中的标签，用于筛选下拉，避免出现空结果死标签。 */
export async function fetchUsedArchiveTags() {
  const { data } = await http.get<ApiResult<string[]>>('/archives/tags')
  return data.data
}

export async function fetchArchiveCategories() {
  const { data } = await http.get<ApiResult<ArchiveCategory[]>>('/categories/tree')
  return data.data
}
