import http from '@/api/http'
import type { Course } from '@/api/course'
import type { Work } from '@/api/work'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface MasterCard {
  userId: number
  realName: string
  nickname?: string
  avatarUrl?: string
  craftType: string
  bio?: string
}

export interface MasterCourse extends Course {
  teacherId: number
  chapterCount: number
}

export interface MasterProfile extends MasterCard {
  works: Work[]
  courses: MasterCourse[]
}

export interface BookingSlot {
  id: number
  masterUserId: number
  slotDate: string
  startTime: string
  endTime: string
  capacity: number
  booked: number
  remaining: number
  createdAt: string
}

export interface SlotPayload {
  slotDate: string
  startTime: string
  endTime: string
  capacity: number
}

export interface Practice {
  id: number
  workId: number
  workTitle: string
  workImageUrl: string
  workStatus: 'PENDING' | 'APPROVED' | 'REJECTED'
  studentUserId: number
  studentName?: string
  courseId?: number
  courseTitle?: string
  assignedMasterId: number
  assignedMasterName?: string
  score?: number
  comment?: string
  reviewedBy?: number
  reviewerName?: string
  reviewedAt?: string
  createdAt: string
}

export async function fetchMasters() {
  const { data } = await http.get<ApiResult<MasterCard[]>>('/masters')
  return data.data
}

export async function fetchMaster(masterUserId: number | string) {
  const { data } = await http.get<ApiResult<MasterProfile>>(`/masters/${masterUserId}`)
  return data.data
}

export async function fetchAvailableSlots(masterUserId: number | string) {
  const { data } = await http.get<ApiResult<BookingSlot[]>>(`/masters/${masterUserId}/slots`)
  return data.data
}

export async function fetchWorkbenchCourses() {
  const { data } = await http.get<ApiResult<MasterCourse[]>>('/masters/workbench/courses')
  return data.data
}

export async function submitPractice(payload: { workId: number; courseId?: number; masterUserId?: number }) {
  const { data } = await http.post<ApiResult<Practice>>('/masters/practices', payload)
  return data.data
}

export async function fetchWorkbenchPractices() {
  const { data } = await http.get<ApiResult<Practice[]>>('/masters/workbench/practices')
  return data.data
}

export async function fetchPracticeImage(id: number) {
  const { data } = await http.get<Blob>(`/masters/practices/${id}/image`, { responseType: 'blob' })
  return data
}

export async function reviewPractice(id: number, payload: { score: number; comment: string }) {
  const { data } = await http.put<ApiResult<Practice>>(`/masters/workbench/practices/${id}/review`, payload)
  return data.data
}

export async function fetchAllPractices() {
  const { data } = await http.get<ApiResult<Practice[]>>('/masters/admin/practices')
  return data.data
}

export async function assignPractice(id: number, masterUserId: number) {
  const { data } = await http.put<ApiResult<Practice>>(`/masters/admin/practices/${id}/assignment`, { masterUserId })
  return data.data
}

export async function auditPractice(id: number, payload: { approved: boolean; remark?: string }) {
  const { data } = await http.put<ApiResult<Practice>>(`/masters/admin/practices/${id}/audit`, payload)
  return data.data
}

export async function fetchMySlots() {
  const { data } = await http.get<ApiResult<BookingSlot[]>>('/masters/workbench/slots')
  return data.data
}

export async function createSlot(payload: SlotPayload) {
  const { data } = await http.post<ApiResult<BookingSlot>>('/masters/workbench/slots', payload)
  return data.data
}

export async function updateSlot(id: number, payload: SlotPayload) {
  const { data } = await http.put<ApiResult<BookingSlot>>(`/masters/workbench/slots/${id}`, payload)
  return data.data
}

export async function deleteSlot(id: number) {
  await http.delete<ApiResult<null>>(`/masters/workbench/slots/${id}`)
}
