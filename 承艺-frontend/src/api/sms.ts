import http from './http'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export async function sendSmsCode(phone: string, purpose: 'LOGIN' | 'REGISTER') {
  const { data } = await http.post<ApiResult<null>>('/auth/sms/send', { phone, purpose })
  return data
}
