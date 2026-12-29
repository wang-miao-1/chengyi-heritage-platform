import axios, { AxiosError, type InternalAxiosRequestConfig } from 'axios'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import http from '@/api/http'

function response(config: InternalAxiosRequestConfig, status: number, data: unknown) {
  return { data, status, statusText: '', headers: {}, config }
}

function unauthorized(config: InternalAxiosRequestConfig) {
  const error = new AxiosError('Unauthorized', 'ERR_BAD_REQUEST', config)
  error.response = response(config, 401, { message: 'expired' })
  return error
}

describe('http token refresh', () => {
  const originalAdapter = http.defaults.adapter

  beforeEach(() => {
    localStorage.clear()
    localStorage.setItem('cy_token', 'expired-access')
    localStorage.setItem('cy_refresh_token', 'valid-refresh')
    localStorage.setItem('cy_user', JSON.stringify({ id: 7, nickname: '学员' }))
  })

  afterEach(() => {
    http.defaults.adapter = originalAdapter
    localStorage.clear()
  })

  it('并发 401 只刷新一次，并使用新令牌重试原请求', async () => {
    const adapter = vi.fn((config: InternalAxiosRequestConfig) => {
      const retry = (config as InternalAxiosRequestConfig & { _retry?: boolean })._retry
      if (config.url === '/protected' && !retry) {
        return Promise.reject(unauthorized(config))
      }
      return Promise.resolve(response(config, 200, { ok: true }))
    })
    http.defaults.adapter = adapter

    const refresh = vi.spyOn(axios, 'post').mockResolvedValue({
      data: {
        code: 0,
        message: 'ok',
        data: {
          token: 'new-access',
          refreshToken: 'valid-refresh',
          user: { id: 7, nickname: '学员', phone: '13800000000', role: 'LEARNER' },
        },
      },
    })

    const [first, second] = await Promise.all([
      http.get('/protected'),
      http.get('/protected'),
    ])

    expect(first.data).toEqual({ ok: true })
    expect(second.data).toEqual({ ok: true })
    expect(refresh).toHaveBeenCalledTimes(1)
    expect(adapter).toHaveBeenCalledTimes(4)
    expect(localStorage.getItem('cy_token')).toBe('new-access')
    const retryConfigs = adapter.mock.calls.slice(2).map(([config]) => config)
    expect(retryConfigs).toHaveLength(2)
    retryConfigs.forEach((config) => {
      expect(config.headers.Authorization).toBe('Bearer new-access')
    })
  })
})
