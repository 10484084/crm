import http, { unwrap } from './http'
import type {
  ApiResponse,
  CustomerDetail,
  CustomerListResult,
  CustomerView,
  FollowView,
  LeadView,
  PageResult,
  ProductGroup,
  ProductView
} from '@/types/api'

export interface CustomerQuery {
  status?: string
  keyword?: string
  page?: number
  size?: number
}

export async function fetchCustomers(params: CustomerQuery): Promise<CustomerListResult> {
  const { data } = await http.get<ApiResponse<CustomerListResult>>('/mobile/customers', { params })
  return unwrap(data)
}

export async function createCustomer(payload: {
  name: string
  contact?: string
  phone?: string
  address?: string
  lat?: number
  lng?: number
  summary?: string
  source?: string
  confirmDuplicate?: boolean
}): Promise<CustomerView> {
  const { data } = await http.post<ApiResponse<CustomerView>>('/mobile/customers', payload)
  return unwrap(data)
}

export async function fetchCustomerDetail(id: number): Promise<CustomerDetail> {
  const { data } = await http.get<ApiResponse<CustomerDetail>>(`/mobile/customers/${id}`)
  return unwrap(data)
}

export async function addCustomerFollow(
  id: number,
  content: string,
  nextFollowAt?: string
): Promise<FollowView> {
  const { data } = await http.post<ApiResponse<FollowView>>(`/mobile/customers/${id}/follows`, {
    content,
    nextFollowAt
  })
  return unwrap(data)
}

export async function abandonCustomer(id: number, reason: string): Promise<void> {
  const { data } = await http.post<ApiResponse<null>>(`/mobile/customers/${id}/abandon`, { reason })
  unwrap(data)
}

export async function fetchLeads(params: {
  keyword?: string
  page?: number
  size?: number
}): Promise<PageResult<LeadView>> {
  const { data } = await http.get<ApiResponse<PageResult<LeadView>>>('/mobile/leads', { params })
  return unwrap(data)
}

export async function claimLead(id: number): Promise<number> {
  const { data } = await http.post<ApiResponse<number>>(`/mobile/leads/${id}/claim`)
  return unwrap(data)
}

export async function fetchProductGroups(): Promise<ProductGroup[]> {
  const { data } = await http.get<ApiResponse<ProductGroup[]>>('/mobile/products/groups')
  return unwrap(data)
}

export async function fetchProducts(params: {
  groupId?: number
  keyword?: string
  page?: number
  size?: number
}): Promise<PageResult<ProductView>> {
  const { data } = await http.get<ApiResponse<PageResult<ProductView>>>('/mobile/products', { params })
  return unwrap(data)
}
