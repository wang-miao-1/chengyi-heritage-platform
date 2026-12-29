import axios, { type InternalAxiosRequestConfig } from 'axios'
import type { UserInfo } from '@/stores/auth'

const TOKEN_KEY = 'cy_token'
const REFRESH_TOKEN_KEY = 'cy_refresh_token'
const USER_KEY = 'cy_user'

interface RefreshResponse {
  code: number
  message: string
  data: {
    token: string
    refreshToken: string
    user: UserInfo
  }
}

type RetryConfig = InternalAxiosRequestConfig & { _retry?: boolean }

// Axios 实例：统一 baseURL、令牌注入、401 单 flight 刷新与退出。
const http = axios.create({
  baseURL: '/api',
  timeout: 20000,
})

http.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY)
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

let refreshPromise: Promise<string | null> | null = null

function clearSession() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(REFRESH_TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}

function redirectToLogin() {
  if (window.location.pathname === '/login') return
  window.location.href = `/login?redirect=${encodeURIComponent(
    window.location.pathname + window.location.search,
  )}`
}

function shouldSkipRefresh(url = '') {
  return url === '/auth/login'
    || url === '/auth/register'
    || url === '/auth/refresh'
    || url.startsWith('/auth/sms/')
}

async function requestNewAccessToken() {
  const refreshToken = localStorage.getItem(REFRESH_TOKEN_KEY)
  if (!refreshToken) return null
  try {
    // 使用独立 Axios 实例，避免刷新请求再次进入 401 拦截器形成循环。
    const { data } = await axios.post<RefreshResponse>('/api/auth/refresh', { refreshToken })
    localStorage.setItem(TOKEN_KEY, data.data.token)
    localStorage.setItem(REFRESH_TOKEN_KEY, data.data.refreshToken)
    localStorage.setItem(USER_KEY, JSON.stringify(data.data.user))
    return data.data.token
  } catch (error) {
    const status = axios.isAxiosError(error) ? error.response?.status : undefined
    if (status === 400 || status === 401 || status === 403) {
      clearSession()
      redirectToLogin()
    }
    // 网络或 5xx 故障保留刷新令牌，允许用户稍后重试。
    return null
  }
}

function refreshAccessToken() {
  if (!refreshPromise) {
    refreshPromise = requestNewAccessToken().finally(() => {
      refreshPromise = null
    })
  }
  return refreshPromise
}

http.interceptors.response.use(
  (response) => response,
  async (error) => {
    const original = error.config as RetryConfig | undefined
    if (error.response?.status !== 401 || !original || original._retry || shouldSkipRefresh(original.url)) {
      return Promise.reject(error)
    }

    original._retry = true
    const hadRefreshToken = Boolean(localStorage.getItem(REFRESH_TOKEN_KEY))
    const token = await refreshAccessToken()
    if (!token) {
      if (!hadRefreshToken) {
        clearSession()
        redirectToLogin()
      }
      return Promise.reject(error)
    }

    original.headers.Authorization = `Bearer ${token}`
    return http(original)
  },
)

export default http
