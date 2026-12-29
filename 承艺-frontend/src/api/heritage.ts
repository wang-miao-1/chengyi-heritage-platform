import http from '@/api/http'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface HeritageEvent {
  id: number
  title: string
  eventDate: string
  description: string | null
  category: 'FESTIVAL' | 'CEREMONY' | 'EXHIBITION' | 'WORKSHOP'
  coverUrl: string | null
  location: string | null
  createdAt: string
}

export async function fetchEventsByMonth(year: number, month: number, category?: string) {
  const { data } = await http.get<ApiResult<HeritageEvent[]>>('/heritage-events', {
    params: { year, month, category },
  })
  return data.data
}

export async function fetchUpcomingEvents(limit = 10) {
  const { data } = await http.get<ApiResult<HeritageEvent[]>>('/heritage-events/upcoming', {
    params: { limit },
  })
  return data.data
}

export async function fetchEventDetail(id: number) {
  const { data } = await http.get<ApiResult<HeritageEvent>>(`/heritage-events/${id}`)
  return data.data
}
