import http from '@/api/http'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface HeritageQuizOption {
  key: string
  text: string
}

export interface HeritageQuizQuestion {
  id: number
  category: string
  question: string
  options: HeritageQuizOption[]
  difficulty: 'EASY' | 'MEDIUM' | 'HARD'
}

export interface HeritageQuizResult {
  correct: boolean
  correctOption: string
  explanation: string | null
  earnedPoints: number
}

export interface HeritageQuizStats {
  answered: number
  correct: number
  accuracy: number
  totalQuestions: number
}

export async function fetchRandomHeritageQuestions(limit = 5, category?: string, difficulty?: string) {
  const { data } = await http.get<ApiResult<HeritageQuizQuestion[]>>('/quizzes/random', {
    params: { limit, category, difficulty },
  })
  return data.data
}

export async function submitHeritageAnswer(questionId: number, selectedOption: string) {
  const { data } = await http.post<ApiResult<HeritageQuizResult>>('/quizzes/submit', {
    questionId,
    selectedOption,
  })
  return data.data
}

export async function fetchHeritageQuizStats() {
  const { data } = await http.get<ApiResult<HeritageQuizStats>>('/quizzes/stats')
  return data.data
}
