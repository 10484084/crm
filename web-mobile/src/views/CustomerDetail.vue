<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showConfirmDialog, showToast } from 'vant'
import { abandonCustomer, addCustomerFollow, fetchCustomerDetail } from '@/api/business'
import { errorMessage } from '@/api/http'
import { fetchQuotes } from '@/api/quote'
import { fetchContracts } from '@/api/contract'
import QuotePreview from '@/components/QuotePreview.vue'
import PageBar from '@/components/PageBar.vue'
import type { ContractView, CustomerDetail, QuoteView } from '@/types/api'

const route = useRoute()
const router = useRouter()
const id = Number(route.params.id)

const detail = ref<CustomerDetail | null>(null)
const quotes = ref<QuoteView[]>([])
const contracts = ref<ContractView[]>([])
const quotePreviewVisible = ref(false)
const quotePreviewId = ref<number>()
const loading = ref(true)
const showFollow = ref(false)
const followContent = ref('')
const following = ref(false)
const showAbandon = ref(false)
const abandoning = ref(false)

const customer = computed(() => detail.value?.customer)
const statusLabels: Record<string, string> = {
  FOLLOWING: '跟进中',
  PENDING_SIGN: '待签约',
  SIGNED: '已签约',
  ABANDONED: '已放弃'
}
const abandonReasons = ['价格不合适', '已有合作方', '联系不上', '需求取消', '其他']

async function load() {
  loading.value = true
  try {
    const [customerDetail, quoteResult, contractResult] = await Promise.all([
      fetchCustomerDetail(id),
      fetchQuotes({ customerId: id, page: 1, size: 50 }),
      fetchContracts({ customerId: id, page: 1, size: 50 })
    ])
    detail.value = customerDetail
    quotes.value = quoteResult.list
    contracts.value = contractResult.list
  } catch (error) {
    showToast(errorMessage(error))
    router.replace('/customers')
  } finally {
    loading.value = false
  }
}

function openFollow() {
  followContent.value = ''
  showFollow.value = true
}

async function submitFollow() {
  if (!followContent.value.trim()) {
    showToast('请输入跟进内容')
    return
  }
  following.value = true
  try {
    await addCustomerFollow(id, followContent.value.trim())
    showToast('跟进记录已保存')
    showFollow.value = false
    await load()
  } catch (error) {
    showToast(errorMessage(error))
  } finally {
    following.value = false
  }
}

async function handleAbandon(reason: string) {  try {
    await showConfirmDialog({
      title: '放弃客户',
      message: `确认放弃「${customer.value?.name}」？原因：${reason}`,
      confirmButtonText: '确认放弃'
    })
  } catch {
    return
  }
  abandoning.value = true
  try {
    await abandonCustomer(id, reason)
    showToast('客户已放弃')
    router.replace('/customers')
  } catch (error) {
    showToast(errorMessage(error))
  } finally {
    abandoning.value = false
  }
}

function onAbandonSelect(action: { name: string }) {
  handleAbandon(action.name)
}

function openQuote(quote: QuoteView) {
  quotePreviewId.value = quote.id
  quotePreviewVisible.value = true
}

function formatTime(value?: string) {
  if (!value) return '-'
  return new Date(value).toLocaleString('zh-CN', { hour12: false })
}

onMounted(load)
</script>

<template>
  <PageBar title="客户详情" back />

  <div v-if="loading" class="screen loading">
    <van-loading size="24px">加载中...</van-loading>
  </div>

  <div v-else-if="customer" class="screen detail-screen">
    <!-- 基本信息 -->
    <div class="card">
      <div class="cust-hd">
        <div class="cust-ic">
          <van-icon name="shop-o" size="22" />
        </div>
        <div class="cust-main">
          <div class="cust-name">{{ customer.name }}</div>
          <div class="cust-addr">{{ customer.address || '未填写地址' }}</div>
        </div>
        <span
          class="tag"
          :class="{
            blue: customer.status === 'FOLLOWING',
            orange: customer.status === 'PENDING_SIGN',
            green: customer.status === 'SIGNED',
            gray: customer.status === 'ABANDONED'
          }"
        >
          {{ statusLabels[customer.status] }}
        </span>
      </div>
      <p v-if="customer.summary" class="cust-summary">{{ customer.summary }}</p>
      <div class="divider"></div>
      <div class="kv"><span class="k">联系人</span><span class="v">{{ customer.contact || customer.phone || '未填写' }}</span></div>
      <div class="kv"><span class="k">联系电话</span><span class="v">{{ customer.phone || '未填写' }}</span></div>
      <div class="kv"><span class="k">归属销售</span><span class="v">{{ customer.ownerName || '未分配' }}</span></div>
      <div class="kv"><span class="k">来源</span><span class="v">{{ customer.source || '手工创建' }}</span></div>
      <div class="kv">
        <span class="k">区域</span>
        <span class="v">{{ `${customer.province || ''}${customer.city || ''}${customer.district || ''}` || '未填写' }}</span>
      </div>
      <div class="kv"><span class="k">地址</span><span class="v">{{ customer.address || '未填写' }}</span></div>
      <div class="kv">
        <span class="k">位置</span>
        <span class="v" :class="{ brand: customer.located }">{{ customer.located ? '已定位' : '未定位' }}</span>
      </div>
      <div class="kv">
        <span class="k">下次跟进</span>
        <span class="v danger">{{ formatTime(customer.nextFollowAt) }}</span>
      </div>
      <div class="kv"><span class="k">创建时间</span><span class="v">{{ formatTime(customer.createdAt) }}</span></div>
    </div>

    <!-- 跟进记录 -->
    <div class="card follow-card">
      <div class="sec-title">
        跟进记录
        <button class="more" type="button" @click="openFollow">+ 添加</button>
      </div>
      <div v-if="!detail?.follows.length" class="empty">还没有跟进记录</div>
      <div v-for="item in detail?.follows" :key="item.id" class="row">
        <div class="ic"><van-icon name="chat-o" size="17" /></div>
        <div class="body">
          <div class="t">{{ item.content }}</div>
          <div class="d">{{ item.operatorName }} · {{ formatTime(item.createdAt) }}</div>
        </div>
      </div>
    </div>

    <!-- 报价记录 -->
    <div class="card">
      <div class="sec-title">
        报价记录
        <button class="more" type="button" @click="router.push(`/quotes/new?customerId=${id}`)">+ 新建报价</button>
      </div>
      <div v-if="quotes.length === 0" class="empty">暂无报价，可点击右上角新建报价</div>
      <div v-for="quote in quotes" :key="quote.id" class="qrow">
        <div class="qi"><van-icon name="bill-o" size="18" /></div>
        <div class="body">
          <div class="t">
            {{ quote.quoteNo }}
            <span class="tag" :class="quote.status === 'DRAFT' ? 'gray' : 'green'">
              {{ quote.status === 'DRAFT' ? '草稿' : '已发送' }}
            </span>
          </div>
          <div class="d">{{ quote.itemCount }} 项商品 · ¥{{ Number(quote.totalAmount).toFixed(2) }}</div>
        </div>
        <div class="ops">
          <button type="button" @click="openQuote(quote)">查看</button>
          <button class="solid" type="button" @click="router.push(`/quotes/${quote.id}/edit`)">修改</button>
        </div>
      </div>
    </div>

    <!-- 合同记录 -->
    <div class="card">
      <div class="sec-title">
        合同记录
        <button class="more" type="button" @click="router.push(`/contracts/new?customerId=${id}`)">+ 生成合同</button>
      </div>
      <div v-if="contracts.length === 0" class="empty">暂无合同</div>
      <div v-for="contract in contracts" :key="contract.id" class="row contract-row" @click="router.push(`/contracts/${contract.id}`)">
        <div class="ic"><van-icon name="description" size="17" /></div>
        <div class="body">
          <div class="t">{{ contract.contractNo }}</div>
          <div class="d">合同额 ¥{{ Number(contract.totalAmount).toFixed(2) }}</div>
        </div>
        <span class="tag gray">
          {{ contract.status === 'PENDING_CUSTOMER' ? '待客户签署' : contract.status === 'PENDING_SALES' ? '待业务员签署' : contract.status === 'ACTIVE' ? '正式成立' : '已作废' }}
        </span>
        <van-icon name="arrow" class="row-arrow" />
      </div>
    </div>

    <!-- 底部操作 -->
    <div class="bottom-actions">
      <button class="btn ghost" type="button" @click="openFollow">记录跟进</button>
      <button
        class="btn danger"
        type="button"
        :disabled="customer.status === 'ABANDONED' || customer.status === 'SIGNED'"
        @click="showAbandon = true"
      >
        放弃该客户
      </button>
    </div>
  </div>

  <!-- 记录跟进 -->
  <div class="mask" :class="{ show: showFollow }" @click.self="showFollow = false">
    <div class="sheet">
      <h3>记录跟进</h3>
      <div class="hint">记录与「{{ customer?.name }}」的沟通内容</div>
      <div class="fi">
        <label>跟进内容 *</label>
        <textarea
          v-model="followContent"
          maxlength="300"
          placeholder="例如：已加微信，客户考虑年后采购收银设备"
        />
      </div>
      <div class="hint">{{ followContent.length }}/300</div>
      <div class="actions">
        <button class="btn ghost" type="button" @click="showFollow = false">取消</button>
        <button class="btn" type="button" :disabled="following" @click="submitFollow">
          {{ following ? '保存中...' : '保存跟进' }}
        </button>
      </div>
    </div>
  </div>

  <!-- 放弃客户 -->
  <div class="mask" :class="{ show: showAbandon }" @click.self="showAbandon = false">
    <div class="sheet">
      <h3>放弃客户</h3>
      <div class="hint">放弃后客户将进入公海，请选择放弃原因</div>
      <div class="fi">
        <label>放弃原因 *</label>
        <div class="reasons">
          <button
            v-for="reason in abandonReasons"
            :key="reason"
            class="reason"
            type="button"
            @click="showAbandon = false; onAbandonSelect({ name: reason })"
          >
            {{ reason }}
          </button>
        </div>
      </div>
      <div class="actions">
        <button class="btn ghost" type="button" @click="showAbandon = false">再想想</button>
      </div>
    </div>
  </div>

  <QuotePreview v-model:show="quotePreviewVisible" :quote-id="quotePreviewId" />
</template>

<style scoped>
.detail-screen {
  padding-bottom: 30px;
}

.loading {
  display: flex;
  justify-content: center;
  padding-top: 80px;
}

.cust-hd {
  display: flex;
  align-items: center;
  gap: 10px;
}

.cust-ic {
  width: 46px;
  height: 46px;
  border-radius: 12px;
  background: var(--brand-soft);
  color: var(--brand);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.cust-main {
  flex: 1;
  min-width: 0;
}

.cust-name {
  font-size: 16px;
  font-weight: 800;
}

.cust-addr {
  margin-top: 3px;
  font-size: 11px;
  color: var(--ink3);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.cust-summary {
  margin: 10px 0 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--ink2);
}

.kv .v.danger {
  color: var(--danger);
}

.kv .v.brand {
  color: var(--brand);
}

.follow-card .row .t {
  white-space: normal;
  line-height: 1.5;
  word-break: break-word;
}

.contract-row {
  cursor: pointer;
}

.row-arrow {
  color: var(--ink3);
}

.qrow .t .tag {
  margin-left: 4px;
}

.bottom-actions {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 14px;
}

.bottom-actions .btn,
.mask .btn {
  margin-top: 0;
}

.btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.reasons {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.reason {
  padding: 8px 12px;
  border: 1px solid var(--line);
  border-radius: 10px;
  background: #f8fafc;
  color: var(--ink2);
  font-size: 13px;
  font-family: inherit;
  cursor: pointer;
}

.reason:active {
  border-color: var(--brand);
  color: var(--brand);
  background: var(--brand-soft);
}

.mask .sheet {
  display: block;
}
</style>
