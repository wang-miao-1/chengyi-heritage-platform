import http from './http'
import type { PageResult } from './work'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface ContentArchive {
  id: number
  name: string
  craftType: string
  categoryId: number | null
  categoryName: string | null
  intro: string | null
  region: string | null
  heritageLevel: string | null
  coverUrl: string | null
  masterId: number | null
  master: { id?: number; nickname?: string } | null
  status: 'DRAFT' | 'PENDING' | 'PUBLISHED' | 'REJECTED'
  reviewRemark: string | null
  viewCount: number
  createdBy: number | null
  createdAt: string
  updatedAt: string | null
}

export interface ContentPost {
  id: number
  userId: number
  content: string
  imageUrls: string[]
  topic: string | null
  status: 'PENDING' | 'PUBLISHED' | 'REJECTED' | 'HIDDEN'
  reviewRemark: string | null
  likeCount: number
  commentCount: number
  viewCount: number
  createdAt: string
  updatedAt: string | null
  author: { id?: number; nickname?: string } | null
}

export interface CategoryNode {
  id: number
  parentId: number | null
  name: string
  level: number
  sort: number
  enabled: boolean
  children: CategoryNode[]
}

export interface CategoryPayload {
  parentId: number | null
  name: string
  sort: number
  enabled: boolean
}

export interface ArchiveTag {
  id: number
  name: string
  enabled: boolean
  sort: number
  createdAt: string
  updatedAt: string | null
}

export interface TagPayload {
  name: string
  sort: number
  enabled: boolean
}

export async function fetchAdminTags(params: { keyword?: string; page: number; size: number }) {
  const { data } = await http.get<ApiResult<PageResult<ArchiveTag>>>('/admin/content/tags', { params })
  return data.data
}

export async function createTag(payload: TagPayload) {
  const { data } = await http.post<ApiResult<ArchiveTag>>('/admin/content/tags', payload)
  return data.data
}

export async function updateTag(id: number, payload: TagPayload) {
  const { data } = await http.put<ApiResult<ArchiveTag>>(`/admin/content/tags/${id}`, payload)
  return data.data
}

export async function updateTagStatus(id: number, enabled: boolean) {
  const { data } = await http.put<ApiResult<ArchiveTag>>(`/admin/content/tags/${id}/status`, { enabled })
  return data.data
}

export async function deleteTag(id: number) {
  await http.delete<ApiResult<void>>(`/admin/content/tags/${id}`)
}

export async function fetchAdminArchives(params: { status?: string; page: number; size: number }) {
  const { data } = await http.get<ApiResult<PageResult<ContentArchive>>>('/admin/content/archives', { params })
  return data.data
}

export async function auditArchive(id: number, approved: boolean, remark?: string) {
  const { data } = await http.put<ApiResult<ContentArchive>>(`/admin/content/archives/${id}/audit`, { approved, remark })
  return data.data
}

export async function fetchAdminPosts(params: { status?: string; page: number; size: number }) {
  const { data } = await http.get<ApiResult<PageResult<ContentPost>>>('/admin/content/posts', { params })
  return data.data
}

export async function auditPost(id: number, approved: boolean, remark?: string) {
  const { data } = await http.put<ApiResult<ContentPost>>(`/admin/content/posts/${id}/audit`, { approved, remark })
  return data.data
}

export async function updatePostVisibility(id: number, status: 'PUBLISHED' | 'HIDDEN') {
  const { data } = await http.put<ApiResult<ContentPost>>(`/admin/content/posts/${id}/visibility`, { status })
  return data.data
}

export async function fetchCategoryTree() {
  const { data } = await http.get<ApiResult<CategoryNode[]>>('/categories/admin/tree')
  return data.data
}

export async function createCategory(payload: CategoryPayload) {
  const { data } = await http.post<ApiResult<CategoryNode>>('/categories', payload)
  return data.data
}

export async function updateCategory(id: number, payload: CategoryPayload) {
  const { data } = await http.put<ApiResult<CategoryNode>>(`/categories/${id}`, payload)
  return data.data
}

export async function updateCategoryStatus(id: number, enabled: boolean) {
  const { data } = await http.put<ApiResult<CategoryNode>>(`/categories/${id}/status`, { enabled })
  return data.data
}

export async function deleteCategory(id: number) {
  await http.delete<ApiResult<void>>(`/categories/${id}`)
}

export async function fetchMyPosts(params: { status?: string; page: number; size: number }) {
  const { data } = await http.get<ApiResult<PageResult<ContentPost>>>('/posts/mine', { params })
  return data.data
}
