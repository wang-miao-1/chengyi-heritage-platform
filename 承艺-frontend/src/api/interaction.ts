import http from '@/api/http'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface InteractionItem {
  id: number
  targetType: 'POST' | 'WORK' | 'ARCHIVE' | 'COMMENT' | 'COURSE'
  targetId: number
  title: string
  imageUrl: string | null
  coverUrl: string | null
  createdAt: string
}

export type FavoriteItem = Omit<InteractionItem, 'targetType'> & {
  targetType: 'POST' | 'WORK' | 'ARCHIVE'
}
export type LikeItem = InteractionItem

export interface FavoriteFolder {
  id: number
  name: string
  createdAt: string
}

// 批量获取点赞/收藏状态：targetType + id 列表
export async function fetchInteractionStatus(targetType: string, targetIds: number[]) {
  const { data } = await http.post<ApiResult<Record<number, { liked: boolean; favorited: boolean }>>>(
    '/interactions/status',
    { targetType, targetIds },
  )
  return data.data
}

export async function toggleLike(targetType: string, targetId: number) {
  const { data } = await http.post<ApiResult<{ liked: boolean; count: number }>>('/interactions/like', {
    targetType,
    targetId,
  })
  return data.data
}

export async function toggleFavorite(targetType: string, targetId: number) {
  const { data } = await http.post<ApiResult<{ favorited: boolean; count: number }>>('/interactions/favorite', {
    targetType,
    targetId,
  })
  return data.data
}

export async function myFavorites(targetType?: string, folderId?: number) {
  const { data } = await http.get<ApiResult<FavoriteItem[]>>('/interactions/favorites', {
    params: { targetType, folderId },
  })
  return data.data
}

export async function fetchFavoriteFolders() {
  const { data } = await http.get<ApiResult<FavoriteFolder[]>>('/interactions/favorite-folders')
  return data.data
}

export async function createFavoriteFolder(name: string) {
  const { data } = await http.post<ApiResult<FavoriteFolder>>('/interactions/favorite-folders', { name })
  return data.data
}

export async function renameFavoriteFolder(id: number, name: string) {
  const { data } = await http.put<ApiResult<FavoriteFolder>>(`/interactions/favorite-folders/${id}`, { name })
  return data.data
}

export async function deleteFavoriteFolder(id: number) {
  await http.delete<ApiResult<void>>(`/interactions/favorite-folders/${id}`)
}

export async function moveFavoritesToFolder(favoriteIds: number[], folderId: number | null) {
  await http.put<ApiResult<void>>('/interactions/favorites/folder', { favoriteIds, folderId })
}

export async function myLikes(targetType?: string) {
  const { data } = await http.get<ApiResult<LikeItem[]>>('/interactions/likes', { params: { targetType } })
  return data.data
}
