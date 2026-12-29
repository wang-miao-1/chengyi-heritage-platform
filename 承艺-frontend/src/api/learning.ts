import http from './http'
import type { Course } from './course'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface CourseLearning {
  course: Course
  currentChapterId: number | null
  completedChapters: number
  totalChapters: number
  lastPosition: number | null
  lastLearnedAt: string | null
}

export interface LearningDashboard {
  courseCount: number
  completedCourseCount: number
  completedChapterCount: number
  courses: CourseLearning[]
}

export async function fetchLearningDashboard() {
  const { data } = await http.get<ApiResult<LearningDashboard>>('/learning/dashboard')
  return data.data
}

export interface CheckInRequest {
  courseId: number
  chapterId: number
  durationMinutes: number
  reflection?: string
}

export interface LearningCheckIn {
  id: number
  courseId: number
  chapterId: number
  checkInDate: string
  durationMinutes: number
  reflection: string | null
  createdAt: string
  updatedAt: string
}

export interface LearningCheckInStats {
  checkInCount: number
  currentStreakDays: number
  totalDurationMinutes: number
}

export interface CourseCertificate {
  certificateNo: string
  courseId: number
  courseTitle: string
  learnerName: string
  issuedAt: string
  valid: boolean
}

export interface CertificateVerification {
  certificateNo: string
  courseTitle: string | null
  learnerName: string | null
  issuedDate: string | null
  valid: boolean
}

export async function createCheckIn(payload: CheckInRequest) {
  const { data } = await http.post<ApiResult<LearningCheckIn>>('/learning/check-ins', payload)
  return data.data
}

export async function fetchCheckIns(params: { courseId?: number; chapterId?: number } = {}) {
  const { data } = await http.get<ApiResult<LearningCheckIn[]>>('/learning/check-ins', { params })
  return data.data
}

export async function fetchCheckInStats(courseId?: number) {
  const { data } = await http.get<ApiResult<LearningCheckInStats>>('/learning/check-ins/stats', {
    params: courseId == null ? {} : { courseId },
  })
  return data.data
}

export async function issueCertificate(courseId: number) {
  const { data } = await http.post<ApiResult<CourseCertificate>>(`/learning/certificates/${courseId}`)
  return data.data
}

export async function fetchCertificates() {
  const { data } = await http.get<ApiResult<CourseCertificate[]>>('/learning/certificates')
  return data.data
}

export async function verifyCertificate(certificateNo: string) {
  const { data } = await http.get<ApiResult<CertificateVerification>>(
    `/learning/certificates/verify/${encodeURIComponent(certificateNo)}`,
  )
  return data.data
}
