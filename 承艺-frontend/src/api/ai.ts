import http from './http'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface PageResult<T> {
  records: T[]
  total: number
  page: number
  size: number
}

export interface ReviewDimension {
  composition: number
  linework: number
  craft: number
  completeness: number
}

export interface ReviewIssue {
  region: string
  problem: string
  suggestion: string
}

export interface ReviewResult {
  score: number
  dimensions: ReviewDimension
  craftType: string
  confidence: number
  isCraftWork?: boolean
  matchScore?: number
  invalidReason?: string
  issues: ReviewIssue[]
  suggestions: string[]
}

export type AiComparisonDimension = 'composition' | 'linework' | 'craft' | 'completeness'

export interface AiWorkComparisonScores {
  composition: number
  linework: number
  craft: number
  completeness: number
  totalScore: number
}

export interface AiWorkComparisonDelta extends AiWorkComparisonScores {}

export interface AiWorkComparisonVersion {
  workId: number
  workTitle: string
  taskId: number
  scores: AiWorkComparisonScores
  finishedAt: string | null
}

export interface AiWorkComparisonVO {
  base: AiWorkComparisonVersion
  target: AiWorkComparisonVersion
  delta: AiWorkComparisonDelta
  improvedDimensions: AiComparisonDimension[]
  regressedDimensions: AiComparisonDimension[]
}

export interface RecognizeResult {
  craftType: string
  confidence: number
  materials: string[]
  brief: string
}

export interface BreakdownResult {
  frames: Array<{
    index: number
    seconds: number
    time: string
    imageUrl: string
    description: string
  }>
  steps: Array<{ seq: number; title: string; content: string }>
  narrationText: string
}

export interface GenerateResult {
  fileId: number
  imageUrl: string
  prompt: string
  revisedPrompt: string | null
}

export interface TtsResult {
  fileId: number
  audioUrl: string
  mime: string
}

export type TaskType = 'REVIEW' | 'RECOGNIZE' | 'BREAKDOWN' | 'GENERATE' | 'TTS'

export interface AiTask<T = ReviewResult> {
  id: number
  workId: number | null
  taskType: TaskType
  archiveId: number | null
  inputUrl: string | null
  status: 'PENDING' | 'RUNNING' | 'SUCCESS' | 'FAILED' | 'CANCELED'
  provider: string | null
  model: string | null
  result: T | null
  errorMsg: string | null
  durationMs: number | null
  tokens: number | null
  retryCount: number
  retryable: boolean
  createdAt: string
  finishedAt: string | null
}

export async function startReview(workId: number) {
  const { data } = await http.post<ApiResult<number>>('/ai/reviews', null, { params: { workId } })
  return data.data
}

export interface AiUsageQuota {
  dailyQuota: number
  usedToday: number
  remainingToday: number
}

/** 当前用户今日 AI 配额，配额数值由后台运营配置决定，前端不写死。 */
export async function fetchAiQuota() {
  const { data } = await http.get<ApiResult<AiUsageQuota>>('/ai/quota')
  return data.data
}

export async function fetchAiWorkComparison(baseWorkId: number, targetWorkId: number) {
  const { data } = await http.get<ApiResult<AiWorkComparisonVO>>('/ai/reviews/compare', {
    params: { baseWorkId, targetWorkId },
  })
  return data.data
}

export async function startRecognize(file: File, archiveId?: number | null) {
  const form = new FormData()
  form.append('file', file)
  if (archiveId) form.append('archiveId', String(archiveId))
  const { data } = await http.post<ApiResult<number>>('/ai/recognize', form)
  return data.data
}

export async function analyzeVideo(file: File, archiveId?: number | null) {
  const form = new FormData()
  form.append('file', file)
  if (archiveId) form.append('archiveId', String(archiveId))
  const { data } = await http.post<ApiResult<number>>('/ai/analyze-video', form, { timeout: 220000 })
  return data.data
}

export async function generatePattern(payload: { prompt: string; referenceFileId?: number; archiveId?: number }) {
  const { data } = await http.post<ApiResult<number>>('/ai/generate', payload)
  return data.data
}

export async function startTts(payload: { text: string; voice?: string }) {
  const { data } = await http.post<ApiResult<number>>('/ai/tts', payload)
  return data.data
}

export async function fetchTask<T = ReviewResult>(id: number) {
  const { data } = await http.get<ApiResult<AiTask<T>>>(`/ai/tasks/${id}`)
  return data.data
}

export async function fetchMyTasks<T = ReviewResult>(params: {
  page?: number
  size?: number
  workId?: number
  taskType?: TaskType
}) {
  const { data } = await http.get<ApiResult<PageResult<AiTask<T>>>>('/ai/tasks/mine', { params })
  return data.data
}

export async function retryTask(id: number) {
  const { data } = await http.post<ApiResult<number>>(`/ai/tasks/${id}/retry`)
  return data.data
}

/** 私有生成物通过带 JWT 的请求读取，再转为可下载/播放的本地 Object URL。 */
export async function fetchProtectedObjectUrl(url: string) {
  const path = url.startsWith('/api/') ? url.slice(4) : url
  const { data } = await http.get<Blob>(path, { responseType: 'blob', timeout: 60000 })
  return URL.createObjectURL(data)
}
