import http from '@/api/http'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface LeaderboardEntry {
  rank: number
  userId: number
  nickname: string
  avatarUrl: string | null
  level: number | null
  value: number
}

export type LeaderboardType = 'points' | 'works' | 'followers'

export async function fetchLeaderboard(type: LeaderboardType, limit = 20) {
  const { data } = await http.get<ApiResult<LeaderboardEntry[]>>(`/leaderboards/${type}`, {
    params: { limit },
  })
  return data.data
}
