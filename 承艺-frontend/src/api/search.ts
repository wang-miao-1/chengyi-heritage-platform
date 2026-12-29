import http from '@/api/http'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface MasterSearchItem {
  userId: number
  nickname: string
  avatarUrl: string | null
  realName: string | null
  craftType: string | null
  bio: string | null
}

export interface SearchResult {
  archives: Array<{ id: number; name: string; craftType: string; intro?: string | null }>
  courses: Array<{ id: number; title: string; craftType: string; intro?: string | null }>
  posts: Array<{ id: number; content: string; topic?: string | null }>
  works: Array<{ id: number; title: string; status?: string }>
  masters: MasterSearchItem[]
}

export interface SearchHistoryItem {
  id: number
  keyword: string
  lastSearchedAt?: string | null
}

export interface HotKeyword {
  keyword: string
  searchCount: number
}

export async function searchAll(keyword: string) {
  const { data } = await http.get<ApiResult<SearchResult>>('/search', { params: { keyword } })
  return data.data
}

export async function fetchSearchHistory() {
  const { data } = await http.get<ApiResult<SearchHistoryItem[]>>('/search/history')
  return data.data
}

export async function deleteSearchHistory(id: number) {
  await http.delete<ApiResult<void>>(`/search/history/${id}`)
}

export async function clearSearchHistory() {
  await http.delete<ApiResult<void>>('/search/history')
}

export async function fetchHotKeywords(limit = 10) {
  const { data } = await http.get<ApiResult<HotKeyword[]>>('/search/hot-keywords', { params: { limit } })
  return data.data
}
