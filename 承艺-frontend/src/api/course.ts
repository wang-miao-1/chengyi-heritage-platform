import http from '@/api/http'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface Course {
  id: number
  title: string
  intro?: string
  craftType: string
  difficulty: 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED'
  status: 'PUBLISHED' | 'DRAFT'
  teacherId?: number
  viewCount: number
  likeCount: number
  chapterCount?: number
  coverUrl?: string
  teacherName?: string
  createdAt?: string
}

export interface Teacher {
  id: number
  nickname: string
  avatarUrl?: string
  bio?: string
}

export interface CourseChapter {
  id: number
  courseId: number
  title: string
  videoUrl?: string
  duration?: number
  content?: string
  seq: number
}

export interface CourseProgress {
  courseId: number
  chapterId: number
  lastPosition: number
  completed: boolean
  updatedAt?: string
}

export interface CourseDetail {
  course: Course
  teacher?: Teacher
  chapters: CourseChapter[]
  progress?: CourseProgress
  chapterProgress: CourseProgress[]
}

export interface CoursePayload {
  title: string
  intro?: string
  coverUrl?: string
  craftType: string
  difficulty: string
}

export interface ChapterPayload {
  title: string
  videoUrl?: string
  duration?: number
  content?: string
  seq?: number
}

export interface PageResult<T> {
  records: T[]
  total: number
  page: number
  size: number
}

export interface LearningNote {
  id: number
  courseId: number
  chapterId: number
  content: string
  position: number
  createdAt: string
  updatedAt: string
}

export interface PracticeSubmission {
  id: number
  courseId: number
  chapterId: number
  workId?: number | null
  imageUrl: string
  remark?: string
  createdAt: string
  workStatus?: 'PENDING' | 'APPROVED' | 'REJECTED' | null
  aiScore?: number | null
}

export interface CourseLearning {
  course: Course
  currentChapterId?: number
  completedChapters: number
  totalChapters: number
  lastPosition: number
  lastLearnedAt?: string
}

export interface LearningDashboard {
  courseCount: number
  completedCourseCount: number
  completedChapterCount: number
  courses: CourseLearning[]
}

export interface LearningPathSummary {
  id: number
  title: string
  description?: string
  nodeCount: number
}

export interface LearningPathNode {
  id: number
  courseId: number
  courseTitle?: string
  title: string
  description?: string
  prerequisiteId?: number
  seq: number
  completed: boolean
  unlocked: boolean
}

export interface LearningPathDetail {
  id: number
  title: string
  description?: string
  nodes: LearningPathNode[]
}

export interface LearningPathNodePayload {
  courseId: number
  title: string
  description?: string
  prerequisiteId?: number
  seq?: number
}

export async function fetchCourses(params: { page: number; size: number; craftType?: string; difficulty?: string }) {
  const { data } = await http.get<ApiResult<PageResult<Course>>>('/courses', { params })
  return data.data
}

export interface CourseFacets {
  crafts: Record<string, number>
  difficulties: Record<string, number>
}

/** 已发布课程按工艺与难度的实际数量，用于隐藏零结果筛选项。 */
export async function fetchCourseFacets() {
  const { data } = await http.get<ApiResult<CourseFacets>>('/courses/facets')
  return data.data
}

export async function fetchManagedCourses(params: { page: number; size: number }) {
  const { data } = await http.get<ApiResult<PageResult<Course>>>('/courses/manage', { params })
  return data.data
}

export async function fetchCourse(id: number) {
  const { data } = await http.get<ApiResult<CourseDetail>>(`/courses/${id}`)
  return data.data
}

export async function createCourse(payload: CoursePayload) {
  const { data } = await http.post<ApiResult<Course>>('/courses', payload)
  return data.data
}

export async function updateCourse(id: number, payload: CoursePayload) {
  const { data } = await http.put<ApiResult<Course>>(`/courses/${id}`, payload)
  return data.data
}

export async function publishCourse(id: number) {
  const { data } = await http.post<ApiResult<Course>>(`/courses/${id}/publish`)
  return data.data
}

export async function deleteCourse(id: number) {
  await http.delete<ApiResult<null>>(`/courses/${id}`)
}

export async function publishChapter(courseId: number, payload: ChapterPayload) {
  const { data } = await http.post<ApiResult<Course>>(`/courses/${courseId}/chapters`, payload)
  return data.data
}

export async function updateChapter(courseId: number, chapterId: number, payload: ChapterPayload) {
  const { data } = await http.put<ApiResult<Course>>(`/courses/${courseId}/chapters/${chapterId}`, payload)
  return data.data
}

export async function deleteChapter(courseId: number, chapterId: number) {
  await http.delete<ApiResult<null>>(`/courses/${courseId}/chapters/${chapterId}`)
}

export async function markProgress(courseId: number, payload: { chapterId: number; position?: number }) {
  const { data } = await http.post<ApiResult<CourseProgress>>(`/courses/${courseId}/progress`, payload)
  return data.data
}

export async function markComplete(courseId: number, chapterId: number) {
  const { data } = await http.post<ApiResult<CourseProgress>>(`/courses/${courseId}/chapters/${chapterId}/complete`)
  return data.data
}

export async function fetchDashboard() {
  const { data } = await http.get<ApiResult<LearningDashboard>>('/learning/dashboard')
  return data.data
}

export async function fetchNotes(courseId: number, chapterId: number) {
  const { data } = await http.get<ApiResult<LearningNote[]>>('/learning/notes', { params: { courseId, chapterId } })
  return data.data
}

export async function createNote(payload: { courseId: number; chapterId: number; content: string; position: number }) {
  const { data } = await http.post<ApiResult<LearningNote>>('/learning/notes', payload)
  return data.data
}

export async function updateNote(id: number, payload: { courseId: number; chapterId: number; content: string; position: number }) {
  const { data } = await http.put<ApiResult<LearningNote>>(`/learning/notes/${id}`, payload)
  return data.data
}

export async function deleteNote(id: number) {
  await http.delete<ApiResult<null>>(`/learning/notes/${id}`)
}

export async function fetchPractices(courseId: number, chapterId: number) {
  const { data } = await http.get<ApiResult<PracticeSubmission[]>>('/learning/practices', { params: { courseId, chapterId } })
  return data.data
}

export async function uploadImage(file: File) {
  const body = new FormData()
  body.append('file', file)
  const { data } = await http.post<ApiResult<{ id: number; url: string }>>('/files', body)
  return data.data
}

export async function submitPractice(payload: { courseId: number; chapterId: number; imageUrl: string; remark?: string; workId?: number }) {
  const { data } = await http.post<ApiResult<PracticeSubmission>>('/learning/practices', payload)
  return data.data
}

export async function fetchLearningPaths() {
  const { data } = await http.get<ApiResult<LearningPathSummary[]>>('/learning-paths')
  return data.data
}

export async function fetchLearningPath(id: number) {
  const { data } = await http.get<ApiResult<LearningPathDetail>>(`/learning-paths/${id}`)
  return data.data
}

export async function createLearningPath(payload: { title: string; description?: string }) {
  const { data } = await http.post<ApiResult<LearningPathSummary>>('/learning-paths', payload)
  return data.data
}

export async function addLearningPathNode(pathId: number, payload: LearningPathNodePayload) {
  const { data } = await http.post<ApiResult<LearningPathDetail>>(`/learning-paths/${pathId}/nodes`, payload)
  return data.data
}

export async function updateLearningPathNode(pathId: number, nodeId: number, payload: LearningPathNodePayload) {
  const { data } = await http.put<ApiResult<LearningPathDetail>>(`/learning-paths/${pathId}/nodes/${nodeId}`, payload)
  return data.data
}

export async function deleteLearningPathNode(pathId: number, nodeId: number) {
  await http.delete<ApiResult<null>>(`/learning-paths/${pathId}/nodes/${nodeId}`)
}
