import http from './http'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export type OperationPosition = 'HOME_BANNER' | 'HOME_RECOMMEND' | 'GALLERY_RECOMMEND' | 'COMMUNITY_RECOMMEND'
export type OperationTargetType = 'ARCHIVE' | 'WORK' | 'POST' | 'COURSE' | 'EXTERNAL' | 'NONE'

export interface OperationPlacement {
  id: number
  position: OperationPosition
  title: string
  subtitle: string | null
  imageUrl: string | null
  targetType: OperationTargetType
  targetId: number | null
  linkUrl: string | null
  sort: number
}

export async function fetchPlacements(position: OperationPosition) {
  const { data } = await http.get<ApiResult<OperationPlacement[]>>('/operations/placements', {
    params: { position },
  })
  return data.data
}
