import http from './http'
import type { UserInfo } from '@/stores/auth'

// 后端统一响应包装：code=0 表示成功
interface ApiResult<T> {
  code: number
  message: string
  data: T
}

export interface LoginResult {
  token: string
  refreshToken: string
  user: UserInfo
}

// 登录：成功后返回 JWT 与用户资料
export async function login(payload: { phone: string; password: string }) {
  const { data } = await http.post<ApiResult<LoginResult>>('/auth/login', payload)
  return data.data
}

// 注册：后端注册后直接返回登录态
export async function register(payload: { phone: string; code: string; password: string; nickname?: string }) {
  const { data } = await http.post<ApiResult<LoginResult>>('/auth/register', payload)
  return data.data
}

export async function loginWithSms(payload: { phone: string; code: string }) {
  const { data } = await http.post<ApiResult<LoginResult>>('/auth/sms/login', payload)
  return data.data
}

export async function registerWithSms(payload: { phone: string; code: string; nickname?: string }) {
  const { data } = await http.post<ApiResult<LoginResult>>('/auth/sms/register', payload)
  return data.data
}

// 拉取当前用户，用于刷新页面后校正本地缓存的角色
export async function fetchMe() {
  const { data } = await http.get<ApiResult<UserInfo>>('/auth/me')
  return data.data
}

// 修改个人资料：字段留空表示不修改
export async function updateProfile(payload: { nickname?: string; avatarUrl?: string }) {
  const { data } = await http.put<ApiResult<UserInfo>>('/auth/me', payload)
  return data.data
}

export interface DemoAccount {
  label: string
  phone: string
  password: string
}

/** 演示账号由后端 demo 环境提供，生产环境该接口不存在。 */
export async function fetchDemoAccounts() {
  const { data } = await http.get<ApiResult<DemoAccount[]>>('/auth/demo-accounts')
  return data.data
}
