import http from './http'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface GrowthLearningStats {
  courseCount: number
  completedCourseCount: number
  startedChapterCount: number
  completedChapterCount: number
  totalChapterCount: number
  chapterCompletionRate: number
  noteCount: number
  practiceCount: number
}

export interface GrowthWorkStats {
  totalCount: number
  exhibitedCount: number
  exhibitionRate: number
}

export interface GrowthAiStats {
  reviewCount: number
  averageScore: number | null
  bestScore: number | null
}

export interface GrowthMasterReviewStats {
  reviewCount: number
  averageScore: number | null
}

export interface MonthlyActivity {
  month: string
  learningCount: number
  noteCount: number
  practiceCount: number
  workCount: number
  aiReviewCount: number
  masterReviewCount: number
  totalCount: number
}

export interface GrowthReport {
  generatedAt: string
  learning: GrowthLearningStats
  works: GrowthWorkStats
  ai: GrowthAiStats
  masterReviews: GrowthMasterReviewStats
  recentActivity: MonthlyActivity[]
  suggestions: string[]
}

export async function fetchGrowthReport() {
  const { data } = await http.get<ApiResult<GrowthReport>>('/learning/growth-report')
  return data.data
}
