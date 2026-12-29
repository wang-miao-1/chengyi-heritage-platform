import http from '@/api/http'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface MasterApplication {
  id: number
  realName: string
  craftType: string
  status: 'PENDING' | 'APPROVED' | 'REJECTED'
  workUrls?: string
  reviewRemark?: string
  createdAt: string
}

export async function applyMaster(data: {
  realName: string
  craftType: string
  bio?: string
  workIds?: number[]
  imageFileIds?: number[]
}) {
  const { data: res } = await http.post<ApiResult<{ id: number; status: string }>>('/master-applications', data)
  return res.data
}

export async function myApplications() {
  const { data } = await http.get<ApiResult<MasterApplication[]>>('/master-applications/mine')
  return data.data
}

export async function listApplications(status?: string) {
  const { data } = await http.get<ApiResult<MasterApplication[]>>('/master-applications', { params: { status } })
  return data.data
}

export async function reviewApplication(id: number, approved: boolean, remark?: string) {
  const { data: res } = await http.put<ApiResult<{ id: number; status: string }>>(`/master-applications/${id}/review`, { approved, remark })
  return res.data
}
