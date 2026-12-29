import http from '@/api/http'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface FollowUser {
  userId: number
  nickname: string
  avatarUrl: string | null
  bio: string | null
  role: string
  followedAt: string
}

export interface FollowStats {
  followerCount: number
  followingCount: number
  isFollowing: boolean
}

export async function toggleFollow(followingId: number) {
  const { data } = await http.post<ApiResult<FollowStats>>('/follows', { followingId })
  return data.data
}

export async function fetchFollowStats(userId: number) {
  const { data } = await http.get<ApiResult<FollowStats>>(`/follows/${userId}/stats`)
  return data.data
}

export async function fetchFollowers(userId: number) {
  const { data } = await http.get<ApiResult<FollowUser[]>>(`/follows/${userId}/followers`)
  return data.data
}

export async function fetchFollowing(userId: number) {
  const { data } = await http.get<ApiResult<FollowUser[]>>(`/follows/${userId}/following`)
  return data.data
}
