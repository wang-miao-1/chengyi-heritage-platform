import http from './http'
import type { PageResult } from './work'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export type CurationStatus = 'DRAFT' | 'PUBLISHED'

export interface CurationItemInput {
  workId: number
  note?: string
}

export interface CurationPayload {
  title: string
  description?: string | null
  coverUrl?: string | null
  status?: CurationStatus
  items?: CurationItemInput[]
}

export interface CurationItem {
  id: number
  title: string | null
  imageUrl: string | null
  ownerId: number | null
  ownerNickname: string | null
  note: string | null
  sortOrder: number | null
  workStatus: 'PENDING' | 'APPROVED' | 'REJECTED' | null
}

export interface CuratedCollection {
  id: number
  ownerId: number
  title: string
  description: string | null
  coverUrl: string | null
  ownerNickname: string | null
  status: CurationStatus
  itemCount: number
  publishedAt: string | null
  createdAt: string
  updatedAt: string
  items: CurationItem[]
}

export interface PublicCurationSummary {
  id: number
  title: string
  description: string | null
  coverUrl: string | null
  ownerNickname: string | null
  itemCount: number
  publishedAt: string
}

export interface PublicCurationItem {
  id: number
  title: string
  imageUrl: string | null
  ownerId: number | null
  ownerNickname: string | null
  note: string | null
}

export interface PublicCurationDetail {
  id: number
  title: string
  description: string | null
  coverUrl: string | null
  ownerNickname: string | null
  itemCount: number
  publishedAt: string
  items: PublicCurationItem[]
}

export async function createCuration(payload: CurationPayload) {
  const { data } = await http.post<ApiResult<CuratedCollection>>('/curations', payload)
  return data.data
}

export async function fetchMyCurations(params: { page?: number; size?: number }) {
  const { data } = await http.get<ApiResult<PageResult<CuratedCollection>>>('/curations/mine', { params })
  return data.data
}

export async function fetchCuration(id: number | string) {
  const { data } = await http.get<ApiResult<CuratedCollection>>(`/curations/${id}`)
  return data.data
}

export async function updateCuration(id: number | string, payload: CurationPayload) {
  const { data } = await http.put<ApiResult<CuratedCollection>>(`/curations/${id}`, payload)
  return data.data
}

export async function replaceCurationItems(id: number | string, items: CurationItemInput[]) {
  const { data } = await http.put<ApiResult<CuratedCollection>>(`/curations/${id}/items`, { items })
  return data.data
}

export async function publishCuration(id: number | string) {
  const { data } = await http.put<ApiResult<CuratedCollection>>(`/curations/${id}/publish`)
  return data.data
}

export async function unpublishCuration(id: number | string) {
  const { data } = await http.put<ApiResult<CuratedCollection>>(`/curations/${id}/unpublish`)
  return data.data
}

export async function deleteCuration(id: number | string) {
  await http.delete<ApiResult<null>>(`/curations/${id}`)
}

export async function fetchPublicCurations(params: { page?: number; size?: number }) {
  const { data } = await http.get<ApiResult<PageResult<PublicCurationSummary>>>('/public/curations', { params })
  return data.data
}

export async function fetchPublicCuration(id: number | string) {
  const { data } = await http.get<ApiResult<PublicCurationDetail>>(`/public/curations/${id}`)
  return data.data
}
