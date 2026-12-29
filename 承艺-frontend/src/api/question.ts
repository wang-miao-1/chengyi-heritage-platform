import http from '@/api/http'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface Question {
  id: number
  userId: number
  userNickname: string
  userAvatar: string | null
  title: string
  content: string
  category: string
  status: 'OPEN' | 'RESOLVED' | 'CLOSED'
  viewCount: number
  answerCount: number
  likeCount: number
  createdAt: string
}

export interface Answer {
  id: number
  questionId: number
  userId: number
  userNickname: string
  userAvatar: string | null
  content: string
  accepted: boolean
  likeCount: number
  createdAt: string
}

export async function fetchQuestions(category?: string, status?: string, keyword?: string) {
  const { data } = await http.get<ApiResult<Question[]>>('/questions', {
    params: { category, status, keyword },
  })
  return data.data
}

export async function fetchQuestion(id: number) {
  const { data } = await http.get<ApiResult<Question>>(`/questions/${id}`)
  return data.data
}

export async function fetchAnswers(questionId: number) {
  const { data } = await http.get<ApiResult<Answer[]>>(`/questions/${questionId}/answers`)
  return data.data
}

export async function createQuestion(title: string, content: string, category = 'GENERAL') {
  const { data } = await http.post<ApiResult<Question>>('/questions', { title, content, category })
  return data.data
}

export async function createAnswer(questionId: number, content: string) {
  const { data } = await http.post<ApiResult<Answer>>(`/questions/${questionId}/answers`, { content })
  return data.data
}

export async function acceptAnswer(answerId: number) {
  const { data } = await http.post<ApiResult<Answer>>(`/questions/answers/${answerId}/accept`)
  return data.data
}

export async function fetchMyQuestions() {
  const { data } = await http.get<ApiResult<Question[]>>('/questions/mine')
  return data.data
}
