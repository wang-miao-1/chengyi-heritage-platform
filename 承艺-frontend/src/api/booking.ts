import http from '@/api/http'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export type BookingStatus = 'PENDING' | 'CONFIRMED' | 'COMPLETED' | 'CANCELLED'

export interface Booking {
  id: number
  userId: number
  userName?: string
  slotId: number
  masterUserId: number
  masterName?: string
  slotDate: string
  startTime: string
  endTime: string
  status: BookingStatus
  remark?: string
  createdAt: string
  confirmedAt?: string
  cancelledAt?: string
  completedAt?: string
}

export async function createBooking(payload: { slotId: number; remark?: string }) {
  const { data } = await http.post<ApiResult<Booking>>('/bookings', payload)
  return data.data
}

export async function fetchMyBookings() {
  const { data } = await http.get<ApiResult<Booking[]>>('/bookings/mine')
  return data.data
}

export async function fetchMasterSchedule() {
  const { data } = await http.get<ApiResult<Booking[]>>('/bookings/master')
  return data.data
}

export async function confirmBooking(id: number) {
  const { data } = await http.put<ApiResult<Booking>>(`/bookings/${id}/confirm`)
  return data.data
}

export async function completeBooking(id: number) {
  const { data } = await http.put<ApiResult<Booking>>(`/bookings/${id}/complete`)
  return data.data
}

export async function cancelBooking(id: number) {
  const { data } = await http.put<ApiResult<Booking>>(`/bookings/${id}/cancel`)
  return data.data
}
