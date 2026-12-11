import http, { unwrap } from './http'
import type {
  ApiResponse,
  CompanySettings,
  NavigationGroup,
  NavigationLink,
  PushResult,
  PushSettings,
  SystemSettings
} from '@/types/api'

export async function fetchSettings(): Promise<SystemSettings> {
  const { data } = await http.get<ApiResponse<SystemSettings>>('/admin/settings')
  return unwrap(data)
}

export async function saveCompany(payload: CompanySettings): Promise<CompanySettings> {
  const { data } = await http.put<ApiResponse<CompanySettings>>('/admin/settings/company', payload)
  return unwrap(data)
}

export async function savePush(payload: Omit<PushSettings, 'lastResult'>): Promise<PushSettings> {
  const { data } = await http.put<ApiResponse<PushSettings>>('/admin/settings/push', payload)
  return unwrap(data)
}

export async function testPush(): Promise<PushResult> {
  const { data } = await http.post<ApiResponse<PushResult>>('/admin/settings/push/test')
  return unwrap(data)
}

export async function fetchNavigation(): Promise<NavigationGroup[]> {
  const { data } = await http.get<ApiResponse<NavigationGroup[]>>('/admin/navigation')
  return unwrap(data)
}

export async function createNavigationGroup(payload: { name: string; sort: number }): Promise<NavigationGroup> {
  const { data } = await http.post<ApiResponse<NavigationGroup>>('/admin/navigation/groups', payload)
  return unwrap(data)
}

export async function updateNavigationGroup(id: number, payload: { name: string; sort: number }): Promise<void> {
  await http.put(`/admin/navigation/groups/${id}`, payload)
}

export async function deleteNavigationGroup(id: number): Promise<void> {
  await http.delete(`/admin/navigation/groups/${id}`)
}

export type SaveNavigationLink = Omit<NavigationLink, 'id'>

export async function createNavigationLink(payload: SaveNavigationLink): Promise<NavigationLink> {
  const { data } = await http.post<ApiResponse<NavigationLink>>('/admin/navigation/links', payload)
  return unwrap(data)
}

export async function updateNavigationLink(id: number, payload: SaveNavigationLink): Promise<void> {
  await http.put(`/admin/navigation/links/${id}`, payload)
}

export async function deleteNavigationLink(id: number): Promise<void> {
  await http.delete(`/admin/navigation/links/${id}`)
}
