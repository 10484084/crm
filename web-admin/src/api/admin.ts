import axios from 'axios'
import http, { unwrap } from './http'
import type {
  ApiResponse,
  AdminDashboard,
  CreateAdminRequest,
  OperationLog,
  PageResult,
  TokenResponse,
  UpdateUserRequest,
  UserProfile,
  UserStats,
  UserView,
  WeComStatus,
  WeComSyncResult
} from '@/types/api'

export async function adminLogin(phone: string, password: string): Promise<TokenResponse> {
  const { data } = await http.post<ApiResponse<TokenResponse>>('/admin/auth/login', { phone, password })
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

export async function fetchMe(): Promise<UserProfile> {
  const { data } = await http.get<ApiResponse<UserProfile>>('/mobile/auth/me')
  return unwrap(data)
}

export async function logout(): Promise<void> {
  await http.post('/auth/logout')
}

export async function fetchDashboard(): Promise<AdminDashboard> {
  const { data } = await http.get<ApiResponse<AdminDashboard>>('/admin/dashboard')
  return unwrap(data)
}

export async function fetchUsers(params: {
  tab: string
  keyword?: string
  page: number
  size: number
}): Promise<PageResult<UserView>> {
  const { data } = await http.get<ApiResponse<PageResult<UserView>>>('/admin/users', { params })
  return unwrap(data)
}

export async function fetchUserStats(): Promise<UserStats> {
  const { data } = await http.get<ApiResponse<UserStats>>('/admin/users/stats')
  return unwrap(data)
}

export async function fetchSalesOptions(): Promise<UserView[]> {
  const { data } = await http.get<ApiResponse<UserView[]>>('/admin/users/options')
  return unwrap(data)
}

export async function approveUser(id: number): Promise<void> {
  await http.post(`/admin/users/${id}/approve`)
}

export async function rejectUser(id: number): Promise<void> {
  await http.post(`/admin/users/${id}/reject`)
}

export async function freezeUser(id: number): Promise<void> {
  await http.post(`/admin/users/${id}/freeze`)
}

export async function unfreezeUser(id: number): Promise<void> {
  await http.post(`/admin/users/${id}/unfreeze`)
}

export async function deleteUser(id: number): Promise<void> {
  await http.delete(`/admin/users/${id}`)
}

export async function createAdmin(payload: CreateAdminRequest): Promise<UserView> {
  const { data } = await http.post<ApiResponse<UserView>>('/admin/users/admins', payload)
  return unwrap(data)
}

export async function updateUser(id: number, payload: UpdateUserRequest): Promise<UserView> {
  const { data } = await http.put<ApiResponse<UserView>>(`/admin/users/${id}`, payload)
  return unwrap(data)
}

export async function fetchWeComStatus(): Promise<WeComStatus> {
  const { data } = await http.get<ApiResponse<WeComStatus>>('/admin/wecom/status')
  return unwrap(data)
}

export async function syncWeComContacts(): Promise<WeComSyncResult> {
  const { data } = await http.post<ApiResponse<WeComSyncResult>>('/admin/wecom/sync')
  return unwrap(data)
}

export async function sendWeComTestMessage(userid: string): Promise<string> {
  const { data } = await http.post<ApiResponse<string>>('/admin/wecom/test-message', null, { params: { userid } })
  return unwrap(data)
}

export async function fetchLogs(params: {
  type?: string
  page: number
  size: number
}): Promise<PageResult<OperationLog>> {
  const { data } = await http.get<ApiResponse<PageResult<OperationLog>>>('/admin/logs', { params })
  return unwrap(data)
}

export async function clearLogs(): Promise<void> {
  await http.delete('/admin/logs')
}
