import http from './http'
import type { PageResult, Work } from './work'
import type { PublicAuthor } from './archive'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface PortfolioStats {
  approvedWorks: number
  totalLikes: number
  avgAiScore: number
  bestAiScore: number
  aiReviewedWorks: number
  completedChapters: number
  completedCourses: number
  distinctCourses: number
}

export interface PortfolioBadge {
  key: string
  title: string
  description: string
  earned: boolean
  progress: number
  current: number
  target: number
}

export interface Portfolio {
  user: PublicAuthor
  joinedAt: string
  stats: PortfolioStats
  badges: PortfolioBadge[]
  works: PageResult<Work>
}

export async function fetchPortfolio(userId: number, page = 1, size = 12) {
  const { data } = await http.get<ApiResult<Portfolio>>(`/portfolio/${userId}`, { params: { page, size } })
  return data.data
}

export async function fetchPortfolioWorks(userId: number, page = 1, size = 12) {
  const { data } = await http.get<ApiResult<PageResult<Work>>>(`/portfolio/${userId}/works`, { params: { page, size } })
  return data.data
}
