import { defineStore } from 'pinia'
import { computed, ref } from 'vue'

export type Role = 'LEARNER' | 'MASTER' | 'ADMIN'

export interface UserInfo {
  id: number
  nickname: string
  phone: string
  role: Role
  avatarUrl?: string | null
  bio?: string | null
  points?: number
  level?: number
}

const TOKEN_KEY = 'cy_token'
const REFRESH_TOKEN_KEY = 'cy_refresh_token'
const USER_KEY = 'cy_user'

function readUser(): UserInfo | null {
  const raw = localStorage.getItem(USER_KEY)
  if (!raw) return null
  try {
    return JSON.parse(raw) as UserInfo
  } catch {
    localStorage.removeItem(USER_KEY)
    return null
  }
}

// 登录态：访问令牌、刷新令牌与用户信息同步持久化。
export const useAuthStore = defineStore('auth', () => {
  const token = ref<string>(localStorage.getItem(TOKEN_KEY) ?? '')
  const user = ref<UserInfo | null>(readUser())

  const isLoggedIn = computed(() => Boolean(token.value))
  const isAdmin = computed(() => user.value?.role === 'ADMIN')

  function setSession(nextToken: string, nextRefreshToken: string, nextUser: UserInfo) {
    token.value = nextToken
    user.value = nextUser
    localStorage.setItem(TOKEN_KEY, nextToken)
    localStorage.setItem(REFRESH_TOKEN_KEY, nextRefreshToken)
    localStorage.setItem(USER_KEY, JSON.stringify(nextUser))
  }

  function updateUser(nextUser: UserInfo) {
    user.value = nextUser
    localStorage.setItem(USER_KEY, JSON.stringify(nextUser))
  }

  function logout() {
    token.value = ''
    user.value = null
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(REFRESH_TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
  }

  // 多标签页退出或登录时同步当前页状态。
  window.addEventListener('storage', (event) => {
    if (event.key === TOKEN_KEY) token.value = event.newValue ?? ''
    if (event.key === USER_KEY) user.value = readUser()
  })

  return { token, user, isLoggedIn, isAdmin, setSession, updateUser, logout }
})
