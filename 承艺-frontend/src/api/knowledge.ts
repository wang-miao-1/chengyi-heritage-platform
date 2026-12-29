import http from '@/api/http'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface DailyKnowledge {
  id: number
  title: string
  content: string
  category: string
  publishDate: string
}

export async function fetchTodayKnowledge() {
  const { data } = await http.get<ApiResult<DailyKnowledge | null>>('/daily-knowledge/today')
  return data.data
}

export async function fetchKnowledgeList(limit = 10) {
  const { data } = await http.get<ApiResult<DailyKnowledge[]>>('/daily-knowledge', {
    params: { limit },
  })
  return data.data
}
