import http from '@/api/http'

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

export interface AdminUser {
  id: number
  phone: string
  nickname?: string
  role: string
  status: string
  createdAt?: string
}

export async function fetchUserPage(params: { page: number; size: number }) {
  const { data } = await http.get<ApiResult<PageResult<AdminUser>>>('/admin/users', { params })
  return data.data
}

export async function updateUserRole(id: number, role: string) {
  const { data: res } = await http.put<ApiResult<boolean>>(`/admin/users/${id}/role`, { role })
  return res.data
}

export async function updateUserStatus(id: number, status: string) {
  const { data: res } = await http.put<ApiResult<boolean>>(`/admin/users/${id}/status`, { status })
  return res.data
}
