import http from '@/api/http'

interface ApiResult<T> { code: number; message: string; data: T }
export interface MasterWorkReview {
  id: number
  workId: number
  workTitle: string
  workImageUrl: string | null
  workStatus: string
  masterUserId: number
  masterNickname: string
  masterAvatarUrl: string | null
  craftsmanshipScore: number
  culturalExpressionScore: number
  creativityScore: number
  completenessScore: number
  totalScore: number
  comment: string
  createdAt: string
  updatedAt: string
}

export interface MasterReviewWork {
  workId: number
  title: string
  imageUrl: string
  description: string | null
  craftStory: string | null
  ownerId: number
  ownerNickname: string | null
  createdAt: string
}

export interface MasterWorkReviewPayload {
  craftsmanshipScore: number
  culturalExpressionScore: number
  creativityScore: number
  completenessScore: number
  comment: string
}

export async function fetchMasterReviewWorks() {
  const { data } = await http.get<ApiResult<MasterReviewWork[]>>('/masters/workbench/review-works')
  return data.data
}

export async function fetchMyMasterReviews() {
  const { data } = await http.get<ApiResult<MasterWorkReview[]>>('/masters/workbench/reviews/mine')
  return data.data
}

export async function saveMasterWorkReview(workId: number, payload: MasterWorkReviewPayload) {
  const { data } = await http.put<ApiResult<MasterWorkReview>>(`/masters/workbench/works/${workId}/review`, payload)
  return data.data
}

export async function fetchPublicMasterReviews(workId: number) {
  const { data } = await http.get<ApiResult<MasterWorkReview[]>>(`/works/${workId}/master-reviews`)
  return data.data
}
