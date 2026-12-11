import http, { unwrap } from './http'
import type {
  ApiResponse,
  ContractView,
  CreateContractRequest,
  PageResult,
  PublicContractView,
  SignResult
} from '@/types/api'

export async function fetchContracts(params: {
  keyword?: string
  status?: string
  customerId?: number
  page?: number
  size?: number
}): Promise<PageResult<ContractView>> {
  const { data } = await http.get<ApiResponse<PageResult<ContractView>>>('/mobile/contracts', { params })
  return unwrap(data)
}

export async function fetchContract(id: number): Promise<ContractView> {
  const { data } = await http.get<ApiResponse<ContractView>>(`/mobile/contracts/${id}`)
  return unwrap(data)
}

export async function createContract(payload: CreateContractRequest): Promise<ContractView> {
  const { data } = await http.post<ApiResponse<ContractView>>('/mobile/contracts', payload)
  return unwrap(data)
}

export async function createSignLink(id: number): Promise<{ contractNo: string; code: string }> {
  const { data } = await http.post<ApiResponse<{ contractNo: string; code: string }>>(`/mobile/contracts/${id}/sign-link`)
  return unwrap(data)
}

export async function salesSignContract(id: number, signatureData: string): Promise<SignResult> {
  const { data } = await http.post<ApiResponse<SignResult>>(`/mobile/contracts/${id}/sales-sign`, { signatureData })
  return unwrap(data)
}

export async function voidContract(id: number, reason: string, memo?: string): Promise<void> {
  const { data } = await http.post<ApiResponse<null>>(`/mobile/contracts/${id}/void`, { reason, memo })
  unwrap(data)
}

export async function fetchPublicContract(contractNo: string, code: string): Promise<PublicContractView> {
  const { data } = await http.get<ApiResponse<PublicContractView>>('/public/contracts/sign', {
    params: { sign: contractNo, code }
  })
  return unwrap(data)
}

export async function clientSignContract(contractNo: string, code: string, signatureData: string): Promise<SignResult> {
  const { data } = await http.post<ApiResponse<SignResult>>('/public/contracts/sign', {
    contractNo,
    code,
    signatureData
  })
  return unwrap(data)
}
