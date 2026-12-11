import http, { unwrap } from './http'
import type {
  ApiResponse,
  CustomerDetail,
  ContractDetail,
  QuoteDetail,
  CustomerListResult,
  ImportPreview,
  LeadView,
  PageResult,
  ProductGroup,
  ProductView,
  SaveProductRequest
} from '@/types/api'

export async function fetchGroups(): Promise<ProductGroup[]> {
  const { data } = await http.get<ApiResponse<ProductGroup[]>>('/admin/product-groups')
  return unwrap(data)
}

export async function createGroup(name: string): Promise<ProductGroup> {
  const { data } = await http.post<ApiResponse<ProductGroup>>('/admin/product-groups', { name })
  return unwrap(data)
}

export async function renameGroup(id: number, name: string): Promise<ProductGroup> {
  const { data } = await http.put<ApiResponse<ProductGroup>>(`/admin/product-groups/${id}`, { name })
  return unwrap(data)
}

export async function deleteGroup(id: number): Promise<void> {
  await http.delete(`/admin/product-groups/${id}`)
}

export async function fetchProducts(params: {
  groupId?: number
  keyword?: string
  status?: string
  page: number
  size: number
}): Promise<PageResult<ProductView>> {
  const { data } = await http.get<ApiResponse<PageResult<ProductView>>>('/admin/products', { params })
  return unwrap(data)
}

export async function createProduct(payload: SaveProductRequest): Promise<ProductView> {
  const { data } = await http.post<ApiResponse<ProductView>>('/admin/products', payload)
  return unwrap(data)
}

export async function updateProduct(id: number, payload: SaveProductRequest): Promise<ProductView> {
  const { data } = await http.put<ApiResponse<ProductView>>(`/admin/products/${id}`, payload)
  return unwrap(data)
}

export async function updateProductPrice(id: number, cost: number, price: number): Promise<ProductView> {
  const { data } = await http.put<ApiResponse<ProductView>>(`/admin/products/${id}/price`, { cost, price })
  return unwrap(data)
}

export async function updateProductStatus(id: number, status: string): Promise<void> {
  await http.put(`/admin/products/${id}/status`, { status })
}

export async function deleteProduct(id: number): Promise<void> {
  await http.delete(`/admin/products/${id}`)
}

export async function fetchAdminLeads(params: {
  keyword?: string
  district?: string
  page: number
  size: number
}): Promise<PageResult<LeadView>> {
  const { data } = await http.get<ApiResponse<PageResult<LeadView>>>('/admin/leads', { params })
  return unwrap(data)
}

export async function fetchLeadDistricts(): Promise<string[]> {
  const { data } = await http.get<ApiResponse<string[]>>('/admin/leads/districts')
  return unwrap(data)
}

export async function assignLead(id: number, salesId: number): Promise<void> {
  await http.post(`/admin/leads/${id}/assign`, { salesId })
}

export async function batchAssignLeads(ids: number[], salesId: number): Promise<number> {
  const { data } = await http.post<ApiResponse<number>>('/admin/leads/batch-assign', { ids, salesId })
  return unwrap(data)
}

export async function previewLeadImport(file: File): Promise<ImportPreview> {
  const form = new FormData()
  form.append('file', file)
  const { data } = await http.post<ApiResponse<ImportPreview>>('/admin/leads/import/preview', form, {
    headers: { 'Content-Type': 'multipart/form-data' },
    timeout: 60000
  })
  return unwrap(data)
}

export async function confirmLeadImport(batchId: number): Promise<number> {
  const { data } = await http.post<ApiResponse<number>>(`/admin/leads/import/${batchId}/confirm`)
  return unwrap(data)
}

export async function downloadLeadTemplate(): Promise<Blob> {
  const response = await http.get('/admin/leads/import/template', { responseType: 'blob' })
  return response.data as Blob
}

export async function fetchAdminCustomers(params: {
  status?: string
  keyword?: string
  ownerId?: number
  page: number
  size: number
}): Promise<CustomerListResult> {
  const { data } = await http.get<ApiResponse<CustomerListResult>>('/admin/customers', { params })
  return unwrap(data)
}

export async function fetchAdminCustomerDetail(id: number): Promise<CustomerDetail> {
  const { data } = await http.get<ApiResponse<CustomerDetail>>(`/admin/customers/${id}`)
  return unwrap(data)
}

export async function reassignCustomer(id: number, ownerId: number): Promise<void> {
  await http.post(`/admin/customers/${id}/reassign`, { ownerId })
}

export async function fetchAdminQuote(id: number): Promise<QuoteDetail> {
  const { data } = await http.get<ApiResponse<QuoteDetail>>(`/admin/quotes/${id}`)
  return unwrap(data)
}

export async function fetchAdminContract(id: number): Promise<ContractDetail> {
  const { data } = await http.get<ApiResponse<ContractDetail>>(`/admin/contracts/${id}`)
  return unwrap(data)
}
