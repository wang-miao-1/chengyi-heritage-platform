import http from '@/api/http'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export type QuizQuestionType = 'SINGLE' | 'MULTIPLE' | 'TRUE_FALSE'
export type CourseQuizStatus = 'DRAFT' | 'PUBLISHED'
export type WrongQuestionStatus = 'ACTIVE' | 'MASTERED'

export interface PublicQuizQuestion {
  id: number
  questionType: QuizQuestionType
  stem: string
  options: string[]
  seq: number
}

export interface PublicCourseQuiz {
  id: number
  courseId: number
  title: string
  passScore: number
  questions: PublicQuizQuestion[]
}

export interface QuizAnswerRequest {
  questionId: number
  selectedOptions: string[]
}

export interface QuizAttemptRequest {
  answers: QuizAnswerRequest[]
}

export interface QuizAttemptAnswer {
  questionId: number
  questionType: QuizQuestionType
  stem: string
  options: string[]
  selectedOptions: string[]
  correctOptions: string[]
  explanation: string | null
  seq: number
  correct: boolean
}

export interface QuizAttemptResult {
  attemptId: number
  quizId: number
  score: number
  correctCount: number
  questionCount: number
  passScore: number
  passed: boolean
  submittedAt: string
  answers: QuizAttemptAnswer[]
}

export interface WrongQuestion {
  id: number
  courseId: number
  quizId: number
  questionId: number
  questionType: QuizQuestionType
  stem: string
  options: string[]
  correctOptions: string[]
  explanation: string | null
  status: WrongQuestionStatus
  wrongCount: number
  retryCount: number
  lastWrongAt: string | null
  masteredAt: string | null
  createdAt: string
  updatedAt: string
}

export interface WrongQuestionRetryRequest {
  selectedOptions: string[]
}

export interface WrongQuestionRetryResult {
  wrongQuestionId: number
  questionId: number
  correct: boolean
  status: WrongQuestionStatus
  wrongCount: number
  retryCount: number
  correctOptions: string[]
  explanation: string | null
  masteredAt: string | null
}

export interface ManagedQuizQuestion {
  id: number
  questionType: QuizQuestionType
  stem: string
  options: string[]
  correctOptions: string[]
  explanation: string | null
  seq: number
}

export interface ManagedCourseQuiz {
  id: number
  courseId: number
  title: string
  passScore: number
  status: CourseQuizStatus
  questions: ManagedQuizQuestion[]
  createdAt: string
  updatedAt: string
}

export interface QuizQuestionUpsertRequest {
  id: number | null
  questionType: QuizQuestionType
  stem: string
  options: string[]
  correctOptions: string[]
  explanation: string | null
}

export interface CourseQuizUpsertRequest {
  title: string
  passScore: number
  status: CourseQuizStatus
  questions: QuizQuestionUpsertRequest[]
}

export interface QuizQuestionStats {
  questionId: number
  stem: string
  seq: number
  answerCount: number
  correctCount: number
  accuracyRate: number
}

export interface CourseQuizStats {
  quizId: number
  attemptCount: number
  learnerCount: number
  averageScore: number
  passRate: number
  questions: QuizQuestionStats[]
}

export async function fetchPublicCourseQuiz(courseId: number) {
  const { data } = await http.get<ApiResult<PublicCourseQuiz | null>>(
    `/learning/quizzes/courses/${courseId}`,
  )
  return data.data
}

export async function fetchPublicQuiz(quizId: number) {
  const { data } = await http.get<ApiResult<PublicCourseQuiz>>(`/learning/quizzes/${quizId}`)
  return data.data
}

export async function submitQuizAttempt(quizId: number, payload: QuizAttemptRequest) {
  const { data } = await http.post<ApiResult<QuizAttemptResult>>(
    `/learning/quizzes/${quizId}/attempts`,
    payload,
  )
  return data.data
}

export async function fetchMyQuizAttempts(quizId: number) {
  const { data } = await http.get<ApiResult<QuizAttemptResult[]>>(
    `/learning/quizzes/${quizId}/attempts/mine`,
  )
  return data.data
}

export async function fetchWrongQuestions(courseId?: number) {
  const { data } = await http.get<ApiResult<WrongQuestion[]>>('/learning/wrong-questions', {
    params: courseId == null ? {} : { courseId },
  })
  return data.data
}

export async function retryWrongQuestion(wrongId: number, payload: WrongQuestionRetryRequest) {
  const { data } = await http.post<ApiResult<WrongQuestionRetryResult>>(
    `/learning/wrong-questions/${wrongId}/retry`,
    payload,
  )
  return data.data
}

export async function fetchManagedCourseQuiz(courseId: number) {
  const { data } = await http.get<ApiResult<ManagedCourseQuiz | null>>(
    `/masters/course-quizzes/courses/${courseId}`,
  )
  return data.data
}

export async function upsertManagedCourseQuiz(courseId: number, payload: CourseQuizUpsertRequest) {
  const { data } = await http.put<ApiResult<ManagedCourseQuiz>>(
    `/masters/course-quizzes/courses/${courseId}`,
    payload,
  )
  return data.data
}

export async function deleteManagedCourseQuiz(courseId: number) {
  const { data } = await http.delete<ApiResult<null>>(
    `/masters/course-quizzes/courses/${courseId}`,
  )
  return data.data
}

export async function fetchManagedCourseQuizStats(courseId: number) {
  const { data } = await http.get<ApiResult<CourseQuizStats>>(
    `/masters/course-quizzes/courses/${courseId}/stats`,
  )
  return data.data
}
