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
  createdAt?: string
}

export interface TokenResponse {
  accessToken: string
  expiresIn: number
  user: UserProfile
}

export interface PageResult<T> {
  list: T[]
  total: number
  page: number
  size: number
}

export interface UserView {
  id: number
  phone: string
  name: string
  role: 'SALES' | 'ADMIN'
  status: 'PENDING' | 'ACTIVE' | 'FROZEN'
  realName?: string
  idVerified?: boolean
  createdAt?: string
  source?: 'LOCAL' | 'WECOM'
  wecomUserid?: string
}

export interface WeComStatus {
  enabled: boolean
  contactConfigured: boolean
  oauthConfigured: boolean
  callbackConfigured: boolean
}

export interface WeComSyncResult {
  total: number
  created: number
  updated: number
  skipped: number
  message: string
}

export interface UserStats {
  pending: number
  sales: number
  frozen: number
  admins: number
}

export interface AdminDashboard {
  metrics: {
    signedAmount: number
    signedCustomers: number
    followingCustomers: number
    pendingQuotes: number
    totalQuotes: number
    pendingContracts: number
  }
  performance: Array<{
    ownerId: number
    ownerName: string
    contractCount: number
    amount: number
    percentage: number
  }>
}

export interface CompanySettings {
  name: string
  phone: string
  address?: string
}

export interface PushResult {
  success: boolean
  message: string
  pushedAt: string
  recipientCount: number
}

export interface PushSettings {
  webhook: string
  pushTime: string
  enabled: boolean
  personal: boolean
  scope: 'ALL' | 'SELECTED'
  ownerIds: number[]
  lastResult?: PushResult
}

export interface SystemSettings {
  company: CompanySettings
  push: PushSettings
}

export interface NavigationLink {
  id: number
  groupId: number
  name: string
  url: string
  sort: number
  enabled: boolean
}

export interface NavigationGroup {
  id: number
  name: string
  sort: number
  links: NavigationLink[]
}

export interface OperationLog {
  id: number
  actorId?: number
  actorName?: string
  actorType?: string
  type: string
  target?: string
  detail?: string
  ip?: string
  createdAt: string
}

export interface CreateAdminRequest {
  name: string
  phone: string
  password: string
}

export interface UpdateUserRequest {
  name: string
  phone: string
  password?: string
  wecomUserid?: string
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
  sort?: number
  vas: ProductVas[]
  specs: ProductSpec[]
}

export interface SaveProductRequest {
  groupId: number
  name: string
  brandCn?: string
  brandEn?: string
  model?: string
  tag?: string
  mode: string
  unit?: string
  cost?: number
  price: number
  channelPrice?: number
  status?: string
  imageUrl?: string
  remark?: string
  sort?: number
  vas: Array<{ name: string; payer?: string; billing?: string; price: number }>
  specs: Array<{ name: string; specValue?: string }>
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

export interface ImportRow {
  name: string
  creditCode?: string
  contact?: string
  rawAddress?: string
  province?: string
  city?: string
  district?: string
  address?: string
}

export interface DuplicateSample {
  name: string
  creditCode?: string
  reason: string
}

export interface InvalidSample {
  rowNumber: number
  name?: string
  reason: string
}

export interface ImportPreview {
  batchId: number
  total: number
  importable: number
  duplicates: number
  invalid: number
  districtCounts: Record<string, number>
  duplicateSamples: DuplicateSample[]
  invalidSamples: InvalidSample[]
  samples: ImportRow[]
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

export interface RelatedTodo {
  id: number
  title: string
  done: boolean
  dueAt: string
}

export interface QuoteBrief {
  id: number
  quoteNo: string
  status: 'DRAFT' | 'SENT'
  totalAmount: number
  itemCount: number
}

export interface ContractBrief {
  id: number
  contractNo: string
  status: 'PENDING_CUSTOMER' | 'PENDING_SALES' | 'ACTIVE' | 'VOIDED'
  totalAmount: number
  createdAt: string
}

export interface QuoteItemDetail {
  id: number
  productId: number
  productName: string
  brand?: string
  model?: string
  mode: string
  unit?: string
  qty: number
  salePrice: number
  costPrice: number
  lineAmount: number
  vas: Array<{ id: number; name: string; payer: string; billing?: string; price: number; qty: number; amount: number }>
}

export interface QuoteDetail {
  id: number
  quoteNo: string
  ownerName?: string
  customerName: string
  status: 'DRAFT' | 'SENT'
  goodsAmount: number
  vasMeAmount: number
  vasSelfAmount: number
  discountAmount: number
  totalAmount: number
  costAmount: number
  profitAmount: number
  remark?: string
  createdAt: string
  items: QuoteItemDetail[]
}

export interface ContractDetail {
  id: number
  contractNo: string
  ownerName?: string
  quoteNo?: string
  customerName: string
  status: ContractBrief['status']
  totalAmount: number
  signerName: string
  signerIdCardMasked?: string
  signerPhone: string
  signerAddress: string
  payType?: string
  payAmount?: number
  clientSignedAt?: string
  salesSignedAt?: string
  voidedAt?: string
  voidedByName?: string
  voidReason?: string
  createdAt: string
  items: Array<{
    id: number
    productName: string
    brand?: string
    model?: string
    mode?: string
    unit?: string
    qty: number
    salePrice: number
    costPrice: number
    lineAmount: number
  }>
  signatures: Array<{ role: string; signatureUrl: string; signedAt: string }>
}

export interface CustomerDetail {
  customer: CustomerView
  follows: FollowView[]
  todos: RelatedTodo[]
  quotes: QuoteBrief[]
  contracts: ContractBrief[]
}
