export interface ApiResponse<T> {
  code: number
  message: string
  data: T
}

export interface UserProfile {
  id: number
  phone: string
  name: string
  role: 'SALES' | 'ADMIN'
  status: 'PENDING' | 'ACTIVE' | 'FROZEN'
  realName?: string
  idVerified: boolean
  idCardMasked?: string
  createdAt?: string
}

export interface TokenResponse {
  accessToken: string
  expiresIn: number
  user: UserProfile
}

export interface DashboardSummary {
  todayTodo: number
  tomorrowTodo: number
  signedCustomers: number
}

export interface CompanySettings {
  name: string
  phone: string
  address?: string
}

export interface SmsSendResult {
  phone: string
  devCode?: string
}

export interface PageResult<T> {
  list: T[]
  total: number
  page: number
  size: number
}

export interface CustomerView {
  id: number
  ownerId: number
  ownerName?: string
  name: string
  contact?: string
  phone?: string
  province?: string
  city?: string
  district?: string
  address?: string
  lat?: number
  lng?: number
  source?: string
  status: 'FOLLOWING' | 'PENDING_SIGN' | 'SIGNED' | 'ABANDONED'
  summary?: string
  nextFollowAt?: string
  createdAt?: string
  located?: boolean
}

export interface CustomerCounts {
  all: number
  following: number
  pendingSign: number
  signed: number
  abandoned: number
}

export interface CustomerListResult extends PageResult<CustomerView> {
  counts: CustomerCounts
}

export interface FollowView {
  id: number
  content: string
  operatorId: number
  operatorName: string
  createdAt: string
}

export interface TodoView {
  id: number
  title: string
  source: string
  dueAt: string
  done: boolean
  completedAt?: string
  memo?: string
  createdAt: string
}

export interface RelatedTodo {
  id: number
  title: string
  done: boolean
  dueAt: string
}

export interface CustomerDetail {
  customer: CustomerView
  follows: FollowView[]
  todos: RelatedTodo[]
  quotes: unknown[]
  contracts: unknown[]
}

export interface LeadView {
  id: number
  name: string
  creditCode?: string
  contact?: string
  phone?: string
  province?: string
  city?: string
  district?: string
  address?: string
  rawAddress?: string
  status: string
  createdAt?: string
}

export interface ProductGroup {
  id: number
  name: string
  sort: number
  productCount: number
}

export interface ProductVas {
  id?: number
  name: string
  payer?: string
  billing?: string
  price: number
  sort?: number
}

export interface ProductSpec {
  id?: number
  name: string
  specValue?: string
  sort?: number
}

export interface ProductView {
  id: number
  groupId: number
  groupName?: string
  name: string
  brandCn?: string
  brandEn?: string
  model?: string
  tag?: string
  mode: 'ONE_TIME' | 'YEARLY' | 'BUYOUT'
  unit?: string
  cost?: number
  price: number
  channelPrice?: number
  status: 'ENABLED' | 'DISABLED'
  imageUrl?: string
  remark?: string
  vas: ProductVas[]
  specs: ProductSpec[]
}

export interface QuoteItemRequest {
  productId: number
  qty: number
  salePrice: number
  vasIds: number[]
}

export interface SaveQuoteRequest {
  customerId: number
  discountAmount: number
  items: QuoteItemRequest[]
  remark?: string
}

export interface QuoteAmounts {
  goodsAmount: number
  vasMeAmount: number
  vasSelfAmount: number
  discountAmount: number
  totalAmount: number
  costAmount: number
  profitAmount: number
}

export interface QuoteVasView {
  id: number
  sourceVasId?: number
  name: string
  payer: 'ME' | 'CUSTOMER'
  billing?: string
  price: number
  qty: number
  amount: number
}

export interface QuoteItemView {
  id: number
  productId: number
  productName: string
  brand?: string
  model?: string
  mode: 'ONE_TIME' | 'YEARLY' | 'BUYOUT'
  unit?: string
  qty: number
  salePrice: number
  costPrice: number
  lineAmount: number
  vas: QuoteVasView[]
}

export interface QuoteChangeView {
  id: number
  oldTotal: number
  newTotal: number
  operatorName: string
  createdAt: string
}

export interface QuoteView extends QuoteAmounts {
  id: number
  quoteNo: string
  ownerId: number
  ownerName?: string
  customerId: number
  customerName: string
  status: 'DRAFT' | 'SENT'
  remark?: string
  version: number
  createdAt: string
  updatedAt?: string
  itemCount: number
  items: QuoteItemView[]
  changes: QuoteChangeView[]
}

export type ContractStatus = 'PENDING_CUSTOMER' | 'PENDING_SALES' | 'ACTIVE' | 'VOIDED'

export interface ContractItemView {
  id?: number
  productName: string
  brand?: string
  model?: string
  mode?: string
  unit?: string
  qty: number
  salePrice: number
  costPrice?: number
  lineAmount: number
}

export interface ContractSignatureView {
  role: 'CUSTOMER' | 'SALES'
  signatureUrl: string
  ip?: string
  signedAt: string
}

export interface ContractView {
  id: number
  contractNo: string
  ownerId: number
  ownerName?: string
  customerId: number
  quoteId: number
  quoteNo?: string
  customerName: string
  status: ContractStatus
  totalAmount: number
  signerName: string
  signerIdCardMasked?: string
  signerPhone: string
  signerAddress: string
  payType?: '定金' | '全款'
  payAmount?: number
  clientSignedAt?: string
  salesSignedAt?: string
  voidedAt?: string
  voidedByName?: string
  voidReason?: string
  createdAt: string
  amounts?: QuoteAmounts
  items: ContractItemView[]
  signatures: ContractSignatureView[]
}

export interface CreateContractRequest {
  customerId: number
  signerName: string
  signerIdCard: string
  signerPhone: string
  signerAddress: string
  payType: '定金' | '全款' | '暂不约定'
  payAmount?: number
}

export interface PublicContractView {
  contractNo: string
  customerName: string
  status: ContractStatus
  totalAmount: number
  signerName: string
  signerIdCard: string
  signerPhone: string
  signerAddress: string
  payType?: '定金' | '全款'
  payAmount?: number
  createdAt: string
  amounts: Omit<QuoteAmounts, 'costAmount' | 'profitAmount'>
  items: ContractItemView[]
  companyName: string
  companyPhone: string
  companyAddress: string
}

export interface SignResult {
  contractNo: string
  status: ContractStatus
  message: string
}
