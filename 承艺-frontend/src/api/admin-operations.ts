import http from './http'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface OperationsStats {
  userCount: number
  archiveCount: number
  publishedArchiveCount: number
  workCount: number
  approvedWorkCount: number
  pendingWorkCount: number
  postCount: number
  publishedPostCount: number
  courseCount: number
  aiTaskCount: number
  aiSuccessCount: number
  totalVisitCount: number
  totalVisitorCount: number
  todayVisitCount: number
  todayVisitorCount: number
}

export type PlacementPosition = 'HOME_BANNER' | 'HOME_RECOMMEND' | 'GALLERY_RECOMMEND' | 'COMMUNITY_RECOMMEND'
export type PlacementTargetType = 'ARCHIVE' | 'WORK' | 'POST' | 'COURSE' | 'EXTERNAL' | 'NONE'

export interface OperationPlacement {
  id: number
  position: PlacementPosition
  title: string
  subtitle: string | null
  imageUrl: string | null
  targetType: PlacementTargetType
  targetId: number | null
  linkUrl: string | null
  sort: number
  enabled: number
  startAt: string | null
  endAt: string | null
  createdAt: string
  updatedAt: string | null
}

export interface PlacementPayload {
  position: PlacementPosition
  title: string
  subtitle: string
  imageUrl: string
  targetType: PlacementTargetType
  targetId: number | null
  linkUrl: string
  sort: number
  enabled: boolean
  startAt: string | null
  endAt: string | null
}

export interface OperationConfig {
  id: number
  configKey: string
  configValue: string | null
  description: string | null
  isPublic: number
  createdAt: string
  updatedAt: string | null
}

export interface OperationConfigPayload {
  key: string
  value: string
  description: string
  isPublic: boolean
}

export async function fetchOperationsStats() {
  const { data } = await http.get<ApiResult<OperationsStats>>('/admin/operations/stats')
  return data.data
}

export async function fetchPlacements(position?: PlacementPosition) {
  const { data } = await http.get<ApiResult<OperationPlacement[]>>('/admin/operations/placements', {
    params: { position },
  })
  return data.data
}

export async function createPlacement(payload: PlacementPayload) {
  const { data } = await http.post<ApiResult<OperationPlacement>>('/admin/operations/placements', payload)
  return data.data
}

export async function updatePlacement(id: number, payload: PlacementPayload) {
  const { data } = await http.put<ApiResult<OperationPlacement>>(`/admin/operations/placements/${id}`, payload)
  return data.data
}

export async function deletePlacement(id: number) {
  await http.delete<ApiResult<void>>(`/admin/operations/placements/${id}`)
}

export async function fetchOperationConfigs() {
  const { data } = await http.get<ApiResult<OperationConfig[]>>('/admin/operations/configs')
  return data.data
}

export async function createOperationConfig(payload: OperationConfigPayload) {
  const { data } = await http.post<ApiResult<OperationConfig>>('/admin/operations/configs', payload)
  return data.data
}

export async function updateOperationConfig(id: number, payload: OperationConfigPayload) {
  const { data } = await http.put<ApiResult<OperationConfig>>(`/admin/operations/configs/${id}`, payload)
  return data.data
}

export async function deleteOperationConfig(id: number) {
  await http.delete<ApiResult<void>>(`/admin/operations/configs/${id}`)
}
