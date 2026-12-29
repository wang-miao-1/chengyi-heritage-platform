import http from '@/api/http'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export async function changePassword(payload: { oldPassword: string; newPassword: string; confirmPassword?: string }) {
  const { data } = await http.post<ApiResult<boolean>>('/auth/change-password', payload)
  return data.data
}

export async function deactivate() {
  const { data } = await http.post<ApiResult<boolean>>('/auth/deactivate')
  return data.data
}

// 别名：deactivateAccount 供 Me.vue 使用
export const deactivateAccount = deactivate
