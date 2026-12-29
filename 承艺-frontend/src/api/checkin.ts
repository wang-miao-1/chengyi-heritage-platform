import http from '@/api/http'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface CheckInStatus {
  checkedToday: boolean
  streakDays: number
  totalDays: number
  todayPoints: number
  nextRewardPoints: number
  recentDates: string[]
}

export interface CheckInRecord {
  checkDate: string
  streakDays: number
  pointsAwarded: number
}

export async function checkIn() {
  const { data } = await http.post<ApiResult<CheckInStatus>>('/checkins')
  return data.data
}

export async function fetchCheckInStatus() {
  const { data } = await http.get<ApiResult<CheckInStatus>>('/checkins/status')
  return data.data
}

export async function fetchCheckInCalendar(year: number, month: number) {
  const { data } = await http.get<ApiResult<CheckInRecord[]>>('/checkins/calendar', {
    params: { year, month },
  })
  return data.data
}
