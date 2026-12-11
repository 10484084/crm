import http, { unwrap } from './http'
import type { ApiResponse, CompanySettings } from '@/types/api'

export async function fetchPublicCompany(): Promise<CompanySettings> {
  const { data } = await http.get<ApiResponse<CompanySettings>>('/public/company')
  return unwrap(data)
}
