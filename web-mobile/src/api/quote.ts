import http, { unwrap } from './http'
import type { ApiResponse, PageResult, QuoteAmounts, QuoteView, SaveQuoteRequest } from '@/types/api'

export async function fetchQuotes(params: {
  keyword?: string
  customerId?: number
  page?: number
  size?: number
}): Promise<PageResult<QuoteView>> {
  const { data } = await http.get<ApiResponse<PageResult<QuoteView>>>('/mobile/quotes', { params })
  return unwrap(data)
}

export async function fetchQuote(id: number): Promise<QuoteView> {
  const { data } = await http.get<ApiResponse<QuoteView>>(`/mobile/quotes/${id}`)
  return unwrap(data)
}

export async function fetchLatestQuote(customerId: number): Promise<QuoteView | null> {
  const { data } = await http.get<ApiResponse<QuoteView>>('/mobile/quotes/latest', { params: { customerId } })
  return unwrap(data)
}

export async function previewQuote(payload: SaveQuoteRequest): Promise<QuoteAmounts> {
  const { data } = await http.post<ApiResponse<QuoteAmounts>>('/mobile/quotes/preview', payload)
  return unwrap(data)
}

export async function createQuote(payload: SaveQuoteRequest): Promise<QuoteView> {
  const { data } = await http.post<ApiResponse<QuoteView>>('/mobile/quotes', payload)
  return unwrap(data)
}

export async function updateQuote(id: number, payload: SaveQuoteRequest): Promise<QuoteView> {
  const { data } = await http.put<ApiResponse<QuoteView>>(`/mobile/quotes/${id}`, payload)
  return unwrap(data)
}
