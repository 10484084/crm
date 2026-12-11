import axios from 'axios'
import http, { unwrap } from './http'
import type { ApiResponse, DashboardSummary, SmsSendResult, TokenResponse, UserProfile } from '@/types/api'

export async function login(phone: string, password: string): Promise<TokenResponse> {
  const { data } = await http.post<ApiResponse<TokenResponse>>('/mobile/auth/login', { phone, password })
  return unwrap(data)
}

export async function refreshSession(): Promise<TokenResponse | null> {
  try {
    const { data } = await axios.post<ApiResponse<TokenResponse>>('/api/auth/refresh', null, {
      withCredentials: true
    })
    if (data.code !== 0) return null
    return data.data
  } catch {
    return null
  }
}

export async function logout(): Promise<void> {
  await http.post('/auth/logout')
}

export async function fetchMe(): Promise<UserProfile> {
  const { data } = await http.get<ApiResponse<UserProfile>>('/mobile/auth/me')
  return unwrap(data)
}

export async function submitRealname(realName: string, idCard: string): Promise<UserProfile> {
  const { data } = await http.put<ApiResponse<UserProfile>>('/mobile/auth/realname', { realName, idCard })
  return unwrap(data)
}

export async function sendSmsCode(phone: string): Promise<SmsSendResult> {
  const { data } = await http.post<ApiResponse<SmsSendResult>>('/public/auth/sms-code', { phone })
  return unwrap(data)
}

export async function register(phone: string, password: string, smsCode: string): Promise<void> {
  const { data } = await http.post<ApiResponse<null>>('/public/auth/register', { phone, password, smsCode })
  unwrap(data)
}

export async function changePassword(oldPassword: string, newPassword: string): Promise<void> {
  const { data } = await http.put<ApiResponse<null>>('/mobile/account/password', { oldPassword, newPassword })
  unwrap(data)
}

export async function changePhone(newPhone: string, smsCode: string): Promise<void> {
  const { data } = await http.put<ApiResponse<null>>('/mobile/account/phone', { newPhone, smsCode })
  unwrap(data)
}

export async function fetchDashboardSummary(): Promise<DashboardSummary> {
  const { data } = await http.get<ApiResponse<DashboardSummary>>('/mobile/dashboard/summary')
  return unwrap(data)
}
