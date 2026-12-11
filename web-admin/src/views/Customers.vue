<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import { fetchAdminContract, fetchAdminCustomerDetail, fetchAdminCustomers, fetchAdminQuote, reassignCustomer } from '@/api/business'
import { fetchSalesOptions } from '@/api/admin'
import { errorMessage } from '@/api/http'
import type { ContractDetail, CustomerDetail, CustomerListResult, CustomerView, QuoteDetail, UserView } from '@/types/api'

const keyword = ref('')
const status = ref('')
const ownerId = ref<number>()
const page = ref(1)
const size = ref(20)
const total = ref(0)
const rows = ref<CustomerView[]>([])
const counts = ref<CustomerListResult['counts']>({ all: 0, following: 0, pendingSign: 0, signed: 0, abandoned: 0 })
const loading = ref(false)
const owners = ref<UserView[]>([])

const statusLabels: Record<string, string> = {
  FOLLOWING: '跟进中',
  PENDING_SIGN: '待签约',
  SIGNED: '已签约',
  ABANDONED: '已放弃'
}

const statusTypes: Record<string, 'primary' | 'warning' | 'success' | 'info'> = {
  FOLLOWING: 'primary',
  PENDING_SIGN: 'warning',
  SIGNED: 'success',
  ABANDONED: 'info'
}

async function loadCustomers() {
  loading.value = true
  try {
    const result = await fetchAdminCustomers({
      keyword: keyword.value.trim() || undefined,
      status: status.value || undefined,
      ownerId: ownerId.value,
      page: page.value,
      size: size.value
    })
    rows.value = result.list
    total.value = result.total
    counts.value = result.counts
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    loading.value = false
  }
}

async function loadOwners() {
  try {
    owners.value = await fetchSalesOptions()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

async function refresh() {
  await Promise.all([loadCustomers(), loadOwners()])
}

function search() {
  page.value = 1
  loadCustomers()
}

function formatTime(value?: string) {
  return value ? new Date(value).toLocaleString('zh-CN', { hour12: false }) : '-'
}

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<CustomerDetail | null>(null)

async function openDetail(row: CustomerView) {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    detail.value = await fetchAdminCustomerDetail(row.id)
  } catch (error) {
    ElMessage.error(errorMessage(error))
    detailVisible.value = false
  } finally {
    detailLoading.value = false
  }
}

const quoteVisible = ref(false)
const quoteDetail = ref<QuoteDetail | null>(null)
const quoteLoading = ref(false)
const contractVisible = ref(false)
const contractDetail = ref<ContractDetail | null>(null)
const contractLoading = ref(false)
const contractStatusLabels: Record<string, string> = {
  PENDING_CUSTOMER: '待客户签署',
  PENDING_SALES: '待业务员签署',
  ACTIVE: '正式成立',
  VOIDED: '已作废'
}

async function openQuote(id: number) {
  quoteVisible.value = true
  quoteLoading.value = true
  quoteDetail.value = null
  try {
    quoteDetail.value = await fetchAdminQuote(id)
  } catch (error) {
    ElMessage.error(errorMessage(error))
    quoteVisible.value = false
  } finally {
    quoteLoading.value = false
  }
}

async function openContract(id: number) {
  contractVisible.value = true
  contractLoading.value = true
  contractDetail.value = null
  try {
    contractDetail.value = await fetchAdminContract(id)
  } catch (error) {
    ElMessage.error(errorMessage(error))
    contractVisible.value = false
  } finally {
    contractLoading.value = false
  }
}

function money(value?: number) {
  return `¥${Number(value || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2 })}`
}

function vasNames(items: Array<{ name: string }>) {
  return items.map(item => item.name).join('、') || '-'
}

const reassignVisible = ref(false)
const reassignTarget = ref<CustomerView | null>(null)
const reassignOwnerId = ref<number>()
const reassigning = ref(false)

function openReassign(row: CustomerView) {
  reassignTarget.value = row
  reassignOwnerId.value = row.ownerId
  reassignVisible.value = true
}

async function submitReassign() {
  if (!reassignTarget.value || !reassignOwnerId.value) {
    ElMessage.warning('请选择业务员')
    return
  }
  reassigning.value = true
  try {
    await reassignCustomer(reassignTarget.value.id, reassignOwnerId.value)
    ElMessage.success('客户已重新分配')
    reassignVisible.value = false
    await loadCustomers()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    reassigning.value = false
  }
}

onMounted(refresh)
</script>

<template>
  <div class="customers-page">
    <div class="card">
      <div class="card-head">
        <h3>全部客户</h3>
        <button class="btn ghost mini" type="button" @click="refresh">刷新</button>
      </div>
      <div class="hint">
        全部 {{ counts.all }} · 跟进中 {{ counts.following }} · 待签约 {{ counts.pendingSign }} · 已签约
        {{ counts.signed }} · 已放弃 {{ counts.abandoned }}
      </div>

      <div class="filters">
        <div class="search">
          <input v-model="keyword" placeholder="🔍 搜索客户 / 联系人" @keyup.enter="search" />
        </div>
        <select v-model.number="ownerId" class="owner-select" @change="search">
          <option :value="undefined">全部业务员</option>
          <option v-for="owner in owners" :key="owner.id" :value="owner.id">
            {{ owner.name }}（{{ owner.phone }}）
          </option>
        </select>
        <button class="btn" type="button" @click="search">查询</button>
      </div>

      <div v-loading="loading" class="table-wrap">
        <table class="table">
          <thead>
            <tr>
              <th>客户</th>
              <th>联系人</th>
              <th>归属</th>
              <th>状态</th>
              <th>地址</th>
              <th class="op-col">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in rows" :key="row.id">
              <td>
                <div class="name-cell">
                  <strong>{{ row.name }}</strong>
                  <span>{{ row.source || '手工创建' }} · {{ formatTime(row.createdAt) }}</span>
                </div>
              </td>
              <td>
                <div class="name-cell">
                  <span class="contact-name">{{ row.contact || '未填写' }}</span>
                  <span>{{ row.phone || '未填写电话' }}</span>
                </div>
              </td>
              <td class="nowrap">{{ row.ownerName || '-' }}</td>
              <td>
                <span
                  class="tag"
                  :class="{
                    blue: row.status === 'FOLLOWING',
                    orange: row.status === 'PENDING_SIGN',
                    green: row.status === 'SIGNED',
                    gray: row.status === 'ABANDONED'
                  }"
                >
                  {{ statusLabels[row.status] }}
                </span>
              </td>
              <td class="addr">{{ row.district || '' }} {{ row.address || '-' }}</td>
              <td class="op-cell">
                <button class="btn mini ghost" type="button" @click="openDetail(row)">查看详情</button>
                <button class="btn mini" type="button" @click="openReassign(row)">重新分配</button>
              </td>
            </tr>
            <tr v-if="!loading && rows.length === 0">
              <td colspan="6"><div class="empty">暂无客户数据</div></td>
            </tr>
          </tbody>
        </table>
      </div>

      <div class="pager">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="size"
          layout="total, prev, pager, next"
          :total="total"
          @current-change="loadCustomers"
        />
      </div>
    </div>

    <!-- 客户详情 -->
    <div v-if="detailVisible" class="modal-mask" @click.self="detailVisible = false">
      <div class="modal-box detail-box">
        <div class="modal-head">
          <h3>客户详情</h3>
          <button class="btn ghost mini" type="button" @click="detailVisible = false">关闭</button>
        </div>

        <div v-loading="detailLoading" class="detail-body">
          <template v-if="detail">
            <div class="detail-title">
              <h4>{{ detail.customer.name }}</h4>
              <span
                class="tag"
                :class="{
                  blue: detail.customer.status === 'FOLLOWING',
                  orange: detail.customer.status === 'PENDING_SIGN',
                  green: detail.customer.status === 'SIGNED',
                  gray: detail.customer.status === 'ABANDONED'
                }"
              >
                {{ statusLabels[detail.customer.status] }}
              </span>
              <span class="detail-owner">归属：{{ detail.customer.ownerName || '-' }}</span>
            </div>

            <div class="kv">
              <div class="kv-item">
                <span class="k">地址</span>
                <span class="v">
                  {{ detail.customer.province || '' }}{{ detail.customer.city || '' }}{{ detail.customer.district || '' }}
                  {{ detail.customer.address || '-' }}
                </span>
              </div>
              <div class="kv-row">
                <div class="kv-item">
                  <span class="k">联系人</span>
                  <span class="v">{{ detail.customer.contact || '-' }}</span>
                </div>
                <div class="kv-item">
                  <span class="k">联系电话</span>
                  <span class="v">{{ detail.customer.phone || '-' }}</span>
                </div>
              </div>
              <div class="kv-row">
                <div class="kv-item">
                  <span class="k">来源</span>
                  <span class="v">{{ detail.customer.source || '-' }}</span>
                </div>
                <div class="kv-item">
                  <span class="k">下次跟进</span>
                  <span class="v">{{ formatTime(detail.customer.nextFollowAt) }}</span>
                </div>
              </div>
              <div class="kv-item">
                <span class="k">当前摘要</span>
                <span class="v">{{ detail.customer.summary || '-' }}</span>
              </div>
            </div>

            <div class="detail-section">
              <div class="sec-title">跟进记录（{{ detail.follows.length }}）</div>
              <div v-if="detail.follows.length === 0" class="empty">暂无跟进记录</div>
              <div v-else class="follow-list">
                <div v-for="follow in detail.follows" :key="follow.id" class="follow-item">
                  <span class="dot"></span>
                  <div class="follow-main">
                    <p>{{ follow.content }}</p>
                    <span>{{ follow.operatorName }} · {{ formatTime(follow.createdAt) }}</span>
                  </div>
                </div>
              </div>
            </div>

            <div class="detail-section">
              <div class="sec-title">待办（{{ detail.todos.length }}）</div>
              <div v-if="detail.todos.length === 0" class="empty">暂无待办</div>
              <div v-else class="todo-list">
                <div v-for="todo in detail.todos" :key="todo.id" class="todo-item">
                  <span class="tag" :class="todo.done ? 'gray' : 'orange'">
                    {{ todo.done ? '已完成' : '待完成' }}
                  </span>
                  <span class="todo-title">{{ todo.title }}</span>
                  <span class="todo-time">{{ formatTime(todo.dueAt) }}</span>
                </div>
              </div>
            </div>

            <div class="detail-section">
              <div class="sec-title">报价记录（{{ detail.quotes.length }}）</div>
              <div v-if="detail.quotes.length === 0" class="empty">暂无报价</div>
              <table v-else class="table sub-table">
                <thead>
                  <tr>
                    <th>报价单号</th>
                    <th>商品项数</th>
                    <th>报价总额</th>
                    <th>状态</th>
                    <th class="op-col">操作</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="quote in detail.quotes" :key="quote.id">
                    <td class="mono">{{ quote.quoteNo }}</td>
                    <td>{{ quote.itemCount }}</td>
                    <td class="amount">{{ money(quote.totalAmount) }}</td>
                    <td>
                      <span class="tag" :class="quote.status === 'DRAFT' ? 'gray' : 'blue'">
                        {{ quote.status === 'DRAFT' ? '草稿' : '已发送' }}
                      </span>
                    </td>
                    <td class="op-cell">
                      <button class="btn mini ghost" type="button" @click="openQuote(quote.id)">查看详情</button>
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>

            <div class="detail-section">
              <div class="sec-title">合同记录（{{ detail.contracts.length }}）</div>
              <div v-if="detail.contracts.length === 0" class="empty">暂无合同</div>
              <table v-else class="table sub-table">
                <thead>
                  <tr>
                    <th>合同号</th>
                    <th>状态</th>
                    <th>合同额</th>
                    <th class="op-col">操作</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="contract in detail.contracts" :key="contract.id">
                    <td class="mono">{{ contract.contractNo }}</td>
                    <td>{{ contractStatusLabels[contract.status] }}</td>
                    <td class="amount">{{ money(contract.totalAmount) }}</td>
                    <td class="op-cell">
                      <button class="btn mini ghost" type="button" @click="openContract(contract.id)">查看详情</button>
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>
          </template>
        </div>
      </div>
    </div>

    <!-- 报价详情 -->
    <div v-if="quoteVisible" class="modal-mask secondary" @click.self="quoteVisible = false">
      <div class="modal-box wide-box">
        <div class="modal-head">
          <h3>报价详情</h3>
          <button class="btn ghost mini" type="button" @click="quoteVisible = false">关闭</button>
        </div>

        <div v-loading="quoteLoading" class="detail-body">
          <template v-if="quoteDetail">
            <div class="kv">
              <div class="kv-row">
                <div class="kv-item">
                  <span class="k">报价单号</span>
                  <span class="v">{{ quoteDetail.quoteNo }}</span>
                </div>
                <div class="kv-item">
                  <span class="k">客户</span>
                  <span class="v">{{ quoteDetail.customerName }}</span>
                </div>
                <div class="kv-item">
                  <span class="k">业务员</span>
                  <span class="v">{{ quoteDetail.ownerName || '-' }}</span>
                </div>
              </div>
              <div class="kv-row">
                <div class="kv-item">
                  <span class="k">商品合计</span>
                  <span class="v">{{ money(quoteDetail.goodsAmount) }}</span>
                </div>
                <div class="kv-item">
                  <span class="k">增值服务</span>
                  <span class="v">{{ money(quoteDetail.vasMeAmount) }}</span>
                </div>
                <div class="kv-item">
                  <span class="k">优惠</span>
                  <span class="v">{{ money(quoteDetail.discountAmount) }}</span>
                </div>
              </div>
              <div class="kv-row">
                <div class="kv-item">
                  <span class="k">报价总额</span>
                  <span class="v amount-strong">{{ money(quoteDetail.totalAmount) }}</span>
                </div>
                <div class="kv-item">
                  <span class="k">成本合计</span>
                  <span class="v">{{ money(quoteDetail.costAmount) }}</span>
                </div>
                <div class="kv-item">
                  <span class="k">本单利润</span>
                  <span class="v">{{ money(quoteDetail.profitAmount) }}</span>
                </div>
              </div>
            </div>

            <div class="sec-title">商品明细</div>
            <table class="table sub-table">
              <thead>
                <tr>
                  <th>商品</th>
                  <th>数量</th>
                  <th>售价</th>
                  <th>成本</th>
                  <th>小计</th>
                  <th>增值服务</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="item in quoteDetail.items" :key="item.id">
                  <td>{{ item.productName }}</td>
                  <td>{{ item.qty }}</td>
                  <td>{{ money(item.salePrice) }}</td>
                  <td>{{ money(item.costPrice) }}</td>
                  <td class="amount">{{ money(item.lineAmount) }}</td>
                  <td>{{ vasNames(item.vas) }}</td>
                </tr>
              </tbody>
            </table>
          </template>
        </div>

        <div class="actions">
          <button class="btn ghost" type="button" @click="quoteVisible = false">关闭</button>
        </div>
      </div>
    </div>

    <!-- 合同详情 -->
    <div v-if="contractVisible" class="modal-mask secondary" @click.self="contractVisible = false">
      <div class="modal-box wide-box">
        <div class="modal-head">
          <h3>合同详情</h3>
          <button class="btn ghost mini" type="button" @click="contractVisible = false">关闭</button>
        </div>

        <div v-loading="contractLoading" class="detail-body">
          <template v-if="contractDetail">
            <div class="kv">
              <div class="kv-row">
                <div class="kv-item">
                  <span class="k">合同号</span>
                  <span class="v">{{ contractDetail.contractNo }}</span>
                </div>
                <div class="kv-item">
                  <span class="k">状态</span>
                  <span class="v">{{ contractStatusLabels[contractDetail.status] }}</span>
                </div>
                <div class="kv-item">
                  <span class="k">客户</span>
                  <span class="v">{{ contractDetail.customerName }}</span>
                </div>
              </div>
              <div class="kv-row">
                <div class="kv-item">
                  <span class="k">归属人</span>
                  <span class="v">{{ contractDetail.ownerName || '-' }}</span>
                </div>
                <div class="kv-item">
                  <span class="k">来源报价</span>
                  <span class="v">{{ contractDetail.quoteNo || '-' }}</span>
                </div>
                <div class="kv-item">
                  <span class="k">合同总额</span>
                  <span class="v amount-strong">{{ money(contractDetail.totalAmount) }}</span>
                </div>
              </div>
              <div class="kv-row">
                <div class="kv-item">
                  <span class="k">签约人</span>
                  <span class="v">{{ contractDetail.signerName }} · {{ contractDetail.signerPhone }}</span>
                </div>
                <div class="kv-item">
                  <span class="k">身份证</span>
                  <span class="v">{{ contractDetail.signerIdCardMasked || '-' }}</span>
                </div>
              </div>
              <div class="kv-item">
                <span class="k">通讯地址</span>
                <span class="v">{{ contractDetail.signerAddress || '-' }}</span>
              </div>
              <div class="kv-row">
                <div class="kv-item">
                  <span class="k">约定收款</span>
                  <span class="v">
                    {{ contractDetail.payType ? `${contractDetail.payType} ${money(contractDetail.payAmount)}` : '暂不约定' }}
                  </span>
                </div>
                <div class="kv-item">
                  <span class="k">成立时间</span>
                  <span class="v">{{ formatTime(contractDetail.salesSignedAt) }}</span>
                </div>
              </div>
              <div v-if="contractDetail.voidReason" class="kv-item">
                <span class="k">作废信息</span>
                <span class="v">
                  {{ contractDetail.voidedByName }} · {{ formatTime(contractDetail.voidedAt) }} ·
                  {{ contractDetail.voidReason }}
                </span>
              </div>
            </div>

            <div class="sec-title">商品快照</div>
            <table class="table sub-table">
              <thead>
                <tr>
                  <th>商品</th>
                  <th>数量</th>
                  <th>售价</th>
                  <th>成本</th>
                  <th>小计</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="item in contractDetail.items" :key="item.id">
                  <td>{{ item.productName }}</td>
                  <td>{{ item.qty }}</td>
                  <td>{{ money(item.salePrice) }}</td>
                  <td>{{ money(item.costPrice) }}</td>
                  <td class="amount">{{ money(item.lineAmount) }}</td>
                </tr>
              </tbody>
            </table>

            <div v-if="contractDetail.signatures.length" class="signatures">
              <div v-for="signature in contractDetail.signatures" :key="signature.role" class="signature">
                <p>{{ signature.role === 'CUSTOMER' ? '客户签名' : '业务员签名' }} · {{ formatTime(signature.signedAt) }}</p>
                <img :src="signature.signatureUrl" alt="手写签名" />
              </div>
            </div>
          </template>
        </div>

        <div class="actions">
          <button class="btn ghost" type="button" @click="contractVisible = false">关闭</button>
        </div>
      </div>
    </div>

    <!-- 重新分配 -->
    <div v-if="reassignVisible" class="modal-mask" @click.self="reassignVisible = false">
      <div class="modal-box reassign-box">
        <h3>重新分配客户</h3>
        <div v-if="reassignTarget" class="reassign-target">{{ reassignTarget.name }}</div>
        <div class="fi">
          <label>新归属人</label>
          <select v-model.number="reassignOwnerId">
            <option :value="undefined" disabled>请选择业务员</option>
            <option v-for="owner in owners" :key="owner.id" :value="owner.id">
              {{ owner.name }}（{{ owner.phone }}）
            </option>
          </select>
        </div>
        <div class="actions">
          <button class="btn ghost" type="button" @click="reassignVisible = false">取消</button>
          <button class="btn" type="button" :disabled="reassigning" @click="submitReassign">
            {{ reassigning ? '分配中...' : '确认分配' }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.customers-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 6px;
}

.card-head h3 {
  margin: 0;
}

.hint {
  font-size: 11px;
  color: var(--ink3);
  margin-bottom: 14px;
}

.filters {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 14px;
  flex-wrap: wrap;
}

.search {
  width: 300px;
  max-width: 100%;
  margin: 0;
}

.owner-select {
  padding: 9px 12px;
  border: 1px solid var(--line);
  border-radius: 10px;
  font-size: 13px;
  font-family: inherit;
  background: #fff;
  color: var(--ink);
  max-width: 240px;
}

.owner-select:focus {
  outline: none;
  border-color: var(--brand);
}

.table-wrap {
  min-height: 120px;
}

.nowrap {
  white-space: nowrap;
}

.op-col {
  width: 170px;
}

.op-cell {
  white-space: nowrap;
}

.op-cell .btn + .btn {
  margin-left: 6px;
}

.name-cell {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.name-cell strong {
  font-size: 13px;
}

.name-cell span {
  font-size: 11px;
  color: var(--ink3);
}

.name-cell .contact-name {
  font-size: 13px;
  color: var(--ink);
}

.addr {
  font-size: 12px;
  color: var(--ink2);
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

/* 弹窗 */
.modal-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}

.modal-head h3 {
  margin: 0;
}

.detail-box {
  width: 660px;
}

.wide-box {
  width: 720px;
}

.reassign-box {
  width: 400px;
}

.secondary {
  z-index: 70;
}

.detail-body {
  min-height: 100px;
}

.detail-title {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 12px;
}

.detail-title h4 {
  margin: 0;
  font-size: 16px;
}

.detail-owner {
  font-size: 13px;
  color: var(--ink2);
}

.kv {
  background: var(--brand-soft);
  border-radius: 12px;
  padding: 12px 14px;
  font-size: 13px;
  line-height: 2;
}

.kv-item {
  display: flex;
  gap: 8px;
  min-width: 0;
}

.kv-row {
  display: flex;
  gap: 28px;
  flex-wrap: wrap;
}

.kv .k {
  color: var(--ink3);
  flex-shrink: 0;
}

.kv .v {
  color: var(--ink);
  word-break: break-all;
}

.amount-strong {
  font-weight: 800;
  color: var(--brand);
}

.detail-section {
  margin-top: 18px;
}

.sec-title {
  font-size: 13px;
  font-weight: 700;
  margin: 16px 0 8px;
}

.follow-list {
  margin: 0;
}

.follow-item {
  display: flex;
  gap: 10px;
  padding: 9px 0;
  border-bottom: 1px dashed var(--line);
}

.follow-item:last-child {
  border-bottom: none;
}

.follow-item .dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: var(--brand);
  margin-top: 7px;
  flex-shrink: 0;
}

.follow-main {
  flex: 1;
}

.follow-main p {
  margin: 0;
  font-size: 13px;
  line-height: 1.6;
}

.follow-main span {
  font-size: 11px;
  color: var(--ink3);
}

.todo-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 7px 0;
  font-size: 13px;
  border-bottom: 1px dashed var(--line);
}

.todo-item:last-child {
  border-bottom: none;
}

.todo-title {
  flex: 1;
}

.todo-time {
  font-size: 11px;
  color: var(--ink3);
  flex-shrink: 0;
}

.sub-table {
  margin-top: 4px;
}

.mono {
  white-space: nowrap;
  font-weight: 700;
  color: var(--brand);
}

.amount {
  white-space: nowrap;
  font-weight: 700;
  color: var(--brand);
}

.signatures {
  display: flex;
  gap: 20px;
  margin-top: 16px;
  flex-wrap: wrap;
}

.signature p {
  margin: 0 0 6px;
  font-size: 12px;
  color: var(--ink3);
}

.signature img {
  width: 180px;
  height: 70px;
  object-fit: contain;
  border: 1px dashed var(--line);
  border-radius: 8px;
}

.reassign-target {
  margin-bottom: 14px;
  padding: 10px 12px;
  background: var(--brand-soft);
  border-radius: 8px;
  font-size: 13px;
  font-weight: 600;
}

.actions {
  display: flex;
  gap: 10px;
  justify-content: flex-end;
  margin-top: 16px;
}

.fi select {
  width: 100%;
}
</style>
