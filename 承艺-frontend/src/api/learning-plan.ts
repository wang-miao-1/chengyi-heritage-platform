import http from '@/api/http'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export type LearningPlanScope = 'current' | 'history' | 'all'
export type LearningPlanStatus = 'ACTIVE' | 'CANCELLED'

export interface LearningPlanVO {
  id: number
  courseId: number
  courseTitle: string | null
  courseCoverUrl: string | null
  weekStart: string
  weekEnd: string
  targetChapters: number
  targetMinutes: number
  status: LearningPlanStatus
  completedChapters: number
  learningMinutes: number
  chapterProgress: number
  minuteProgress: number
  completed: boolean
  overdue: boolean
  reminderMessage: string | null
  cancelledAt: string | null
  createdAt: string
  updatedAt: string
}

export interface LearningPlanPayload {
  courseId: number
  weekStart: string
  targetChapters: number
  targetMinutes: number
}

export async function fetchLearningPlans(scope: LearningPlanScope = 'all') {
  const { data } = await http.get<ApiResult<LearningPlanVO[]>>('/learning/plans', {
    params: { scope },
  })
  return data.data
}

export async function fetchLearningPlan(id: number) {
  const { data } = await http.get<ApiResult<LearningPlanVO>>(`/learning/plans/${id}`)
  return data.data
}

export async function createLearningPlan(payload: LearningPlanPayload) {
  const { data } = await http.post<ApiResult<LearningPlanVO>>('/learning/plans', payload)
  return data.data
}

export async function updateLearningPlan(id: number, payload: LearningPlanPayload) {
  const { data } = await http.put<ApiResult<LearningPlanVO>>(`/learning/plans/${id}`, payload)
  return data.data
}

export async function cancelLearningPlan(id: number) {
  const { data } = await http.put<ApiResult<LearningPlanVO>>(`/learning/plans/${id}/cancel`)
  return data.data
}
