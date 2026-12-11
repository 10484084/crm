import axios, { type AxiosError, type InternalAxiosRequestConfig } from 'axios'
import type { ApiResponse, TokenResponse } from '@/types/api'

export const ACCESS_TOKEN_KEY = 'admin_access_token'
export const USER_KEY = 'admin_user'

export class ApiError extends Error {
  constructor(public code: number, message: string) {
    super(message)
  }
}

const http = axios.create({
  baseURL: '/api',
  timeout: 15000,
  withCredentials: true
})

http.interceptors.request.use((config) => {
  const token = localStorage.getItem(ACCESS_TOKEN_KEY)
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

interface RetryConfig extends InternalAxiosRequestConfig {
  _retry?: boolean
}

let refreshPromise: Promise<string | null> | null = null

function refreshAccessToken(): Promise<string | null> {
  if (!refreshPromise) {
    refreshPromise = axios
      .post<ApiResponse<TokenResponse>>('/api/auth/refresh', null, { withCredentials: true })
      .then((response) => {
        if (response.data.code !== 0) return null
        localStorage.setItem(ACCESS_TOKEN_KEY, response.data.data.accessToken)
        localStorage.setItem(USER_KEY, JSON.stringify(response.data.data.user))
        return response.data.data.accessToken
      })
      .catch(() => null)
      .finally(() => {
        refreshPromise = null
      })
  }
  return refreshPromise
}

http.interceptors.response.use(
  (response) => response,
  async (error: AxiosError<ApiResponse<unknown>>) => {
    const config = error.config as RetryConfig | undefined
    const unauthorized = error.response?.status === 401
    const authRequest = config?.url?.includes('/auth/')
    if (unauthorized && config && !config._retry && !authRequest) {
      config._retry = true
      const token = await refreshAccessToken()
      if (token) {
        config.headers.Authorization = `Bearer ${token}`
        return http(config)
      }
      localStorage.removeItem(ACCESS_TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
      if (!window.location.pathname.startsWith('/login')) {
        window.location.assign('/login')
      }
    }
    return Promise.reject(error)
  }
)

export function unwrap<T>(response: ApiResponse<T>): T {
  if (response.code !== 0) {
    throw new ApiError(response.code, response.message)
  }
  return response.data
}

export function errorMessage(error: unknown): string {
  if (error instanceof ApiError) return error.message
  if (axios.isAxiosError(error)) {
    const data = error.response?.data as ApiResponse<unknown> | undefined
    if (data?.message) return data.message
    if (error.code === 'ECONNABORTED') return '请求超时，请稍后重试'
    if (!error.response) return '网络异常，请检查网络连接'
  }
  return '操作失败，请稍后重试'
}

export default http
