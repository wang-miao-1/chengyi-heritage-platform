import http from '@/api/http'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface Badge {
  code: string
  name: string
  description: string
  icon: string
  earnedAt: string | null
}

export interface PointsOverview {
  points: number
  level: number
  levelProgress: number
  nextLevelPoints: number
  currentLevelPoints: number
  badges: Badge[]
}

export interface PointLog {
  id: number
  points: number
  reason: string
  sourceType: string | null
  sourceId: number | null
  createdAt: string
}

export async function fetchPointsOverview() {
  const { data } = await http.get<ApiResult<PointsOverview>>('/points/overview')
  return data.data
}

export async function fetchBadges() {
  const { data } = await http.get<ApiResult<Badge[]>>('/points/badges')
  return data.data
}

export async function fetchPointLogs() {
  const { data } = await http.get<ApiResult<PointLog[]>>('/points/logs')
  return data.data
}
