<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showToast } from 'vant'
import { fetchCustomers, fetchProductGroups, fetchProducts } from '@/api/business'
import { createQuote, fetchQuote, previewQuote, updateQuote } from '@/api/quote'
import { errorMessage } from '@/api/http'
import PageBar from '@/components/PageBar.vue'
import type { CustomerView, ProductGroup, ProductView, QuoteAmounts, SaveQuoteRequest } from '@/types/api'

interface FormItem {
  product: ProductView
  qty: number
  salePrice: number
  vasIds: number[]
}

const route = useRoute()
const router = useRouter()
const editId = computed(() => route.params.id ? Number(route.params.id) : undefined)
const customers = ref<CustomerView[]>([])
const customerId = ref<number>()
const customerKeyword = ref('')
const customerPicker = ref(false)
const items = ref<FormItem[]>([])
const discount = ref(0)
const remark = ref('')
const amounts = ref<QuoteAmounts>({ goodsAmount: 0, vasMeAmount: 0, vasSelfAmount: 0, discountAmount: 0, totalAmount: 0, costAmount: 0, profitAmount: 0 })
const previewing = ref(false)
const submitting = ref(false)
const loading = ref(true)
let previewTimer: ReturnType<typeof setTimeout> | undefined

const selectedCustomer = computed(() => customers.value.find(item => item.id === customerId.value))
const filteredCustomers = computed(() => {
  const keyword = customerKeyword.value.trim().toLowerCase()
  if (!keyword) return customers.value
  return customers.value.filter(item => [item.name, item.contact, item.phone, item.address]
    .filter(Boolean).some(value => String(value).toLowerCase().includes(keyword)))
})
const discountExceeded = computed(() => discount.value > amounts.value.goodsAmount + amounts.value.vasMeAmount)

function payload(): SaveQuoteRequest | null {
  if (!customerId.value) return null
  return {
    customerId: customerId.value,
    discountAmount: Number(discount.value || 0),
    remark: remark.value.trim() || undefined,
    items: items.value.map(item => ({
      productId: item.product.id,
      qty: item.qty,
      salePrice: Number(item.salePrice || 0),
      vasIds: item.vasIds
    }))
  }
}

async function loadCustomers() {
  const result = await fetchCustomers({ page: 1, size: 100 })
  customers.value = result.list
}

async function loadEdit() {
  if (!editId.value) return
  const [quote, productResult] = await Promise.all([fetchQuote(editId.value), fetchProducts({ page: 1, size: 100 })])
  customerId.value = quote.customerId
  discount.value = Number(quote.discountAmount)
  remark.value = quote.remark || ''
  const productMap = new Map(productResult.list.map(product => [product.id, product]))
  items.value = quote.items.map(item => {
    const product = productMap.get(item.productId)
    if (!product) throw new Error(`商品「${item.productName}」已停用，请删除后重新选品`)
    return {
      product,
      qty: item.qty,
      salePrice: Number(item.salePrice),
      vasIds: product.vas.filter(option => item.vas.some(saved => saved.name === option.name && saved.payer === option.payer))
        .map(option => option.id!)
    }
  })
}

async function initialize() {
  loading.value = true
  try {
    await loadCustomers()
    if (editId.value) {
      await loadEdit()
    } else {
      const requestedId = Number(route.query.customerId)
      customerId.value = customers.value.some(item => item.id === requestedId) ? requestedId : customers.value[0]?.id
    }
  } catch (error) {
    showToast(errorMessage(error))
  } finally {
    loading.value = false
  }
}

function selectCustomer(customer: CustomerView) {
  customerId.value = customer.id
  customerPicker.value = false
}

const productPicker = ref(false)
const groups = ref<ProductGroup[]>([])
const products = ref<ProductView[]>([])
const groupId = ref<number>()
const productKeyword = ref('')
const productLoading = ref(false)

async function openProductPicker() {
  productPicker.value = true
  productLoading.value = true
  try {
    const [groupResult, productResult] = await Promise.all([
      fetchProductGroups(),
      fetchProducts({ groupId: groupId.value, keyword: productKeyword.value || undefined, page: 1, size: 100 })
    ])
    groups.value = groupResult
    products.value = productResult.list
  } catch (error) {
    showToast(errorMessage(error))
  } finally {
    productLoading.value = false
  }
}

async function selectGroup(id?: number) {
  groupId.value = id
  productLoading.value = true
  try {
    products.value = (await fetchProducts({ groupId: id, keyword: productKeyword.value || undefined, page: 1, size: 100 })).list
  } finally {
    productLoading.value = false
  }
}

let productTimer: ReturnType<typeof setTimeout> | undefined
watch(productKeyword, () => {
  if (!productPicker.value) return
  if (productTimer) clearTimeout(productTimer)
  productTimer = setTimeout(() => selectGroup(groupId.value), 300)
})

function addProduct(product: ProductView) {
  const existing = items.value.find(item => item.product.id === product.id)
  if (existing) {
    existing.qty += 1
  } else {
    items.value.push({ product, qty: 1, salePrice: Number(product.price), vasIds: [] })
  }
  productPicker.value = false
  showToast(`已添加 ${product.name}`)
}

function removeItem(index: number) {
  items.value.splice(index, 1)
}

async function calculate() {
  const request = payload()
  if (!request || request.items.length === 0) {
    amounts.value = { goodsAmount: 0, vasMeAmount: 0, vasSelfAmount: 0, discountAmount: 0, totalAmount: 0, costAmount: 0, profitAmount: 0 }
    return
  }
  previewing.value = true
  try {
    amounts.value = await previewQuote(request)
  } catch (error) {
    showToast(errorMessage(error))
  } finally {
    previewing.value = false
  }
}

function scheduleCalculate() {
  if (previewTimer) clearTimeout(previewTimer)
  previewTimer = setTimeout(calculate, 350)
}

watch([items, discount, customerId], scheduleCalculate, { deep: true })

async function submit() {
  const request = payload()
  if (!request) {
    showToast('请先选择报价客户')
    return
  }
  if (request.items.length === 0) {
    showToast('先选至少一个商品')
    return
  }
  if (discountExceeded.value) {
    showToast('优惠金额超出可优惠上限')
    return
  }
  submitting.value = true
  try {
    const saved = editId.value ? await updateQuote(editId.value, request) : await createQuote(request)
    showToast(editId.value ? '报价已覆盖保存' : `报价 ${saved.quoteNo} 已生成`)
    router.replace({ path: '/quotes', query: editId.value ? {} : { view: saved.id } })
  } catch (error) {
    showToast(errorMessage(error))
  } finally {
    submitting.value = false
  }
}

function money(value?: number) {
  return `¥${Number(value || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2 })}`
}

const modeLabels: Record<string, string> = { ONE_TIME: '一次性', YEARLY: '年费', BUYOUT: '买断' }

onMounted(initialize)
onBeforeUnmount(() => {
  if (previewTimer) clearTimeout(previewTimer)
  if (productTimer) clearTimeout(productTimer)
})
</script>

<template>
  <input id="quote-history-toggle" class="sheet-toggle" type="checkbox" />
  <PageBar :title="editId ? '修改报价' : '新建报价'" back>
    <label class="history-link" for="quote-history-toggle">历史报价</label>
  </PageBar>

  <div v-if="loading" class="screen form-loading">
    <van-loading size="24px">加载中...</van-loading>
  </div>

  <div v-else class="screen quote-form-page">
    <!-- 客户选择 -->
    <section class="card customer-card">
      <input
        class="customer-input"
        :value="selectedCustomer?.name || ''"
        readonly
        placeholder="搜索或选择客户"
        @click="customerPicker = true"
      />
      <button class="btn mini" type="button" @click="customerPicker = true">选择客户</button>
    </section>

    <!-- 已添加商品 -->
    <section class="card items-card">
      <div class="sec-title">
        已添加商品
        <span class="more">{{ items.length }} 项</span>
      </div>

      <div v-if="items.length === 0" class="empty">还没添加商品，点下方按钮去选</div>

      <div v-for="(item, index) in items" :key="item.product.id" class="row quote-item">
        <button class="qty-btn remove" type="button" title="移除该商品" @click="removeItem(index)">−</button>
        <div class="body">
          <div class="item-head">
            <div class="item-name">
              <span class="nm">{{ item.product.name }}</span>
              <span
                class="tag"
                :class="item.product.mode === 'YEARLY' ? 'orange' : item.product.mode === 'BUYOUT' ? 'cyan' : 'gray'"
              >{{ modeLabels[item.product.mode] }}</span>
            </div>
            <span class="line-sum">{{ money(item.salePrice * item.qty) }}</span>
          </div>

          <div class="item-meta">
            {{ [item.product.brandCn, item.product.model].filter(Boolean).join(' · ') || '暂无品牌型号' }}
            <template v-if="item.product.unit"> · {{ item.product.unit }}</template>
          </div>

          <div class="qprice-cols">
            <div class="qty-wrap">
              <span class="qty-label">数量</span>
              <button class="qty-btn" type="button" @click="item.qty = Math.max(1, item.qty - 1)">−</button>
              <span class="qty-num">{{ item.qty }}</span>
              <button class="qty-btn" type="button" @click="item.qty += 1">+</button>
            </div>
            <div class="qcost">成本 {{ money(item.product.cost) }}</div>
            <div class="qprice">
              <span class="qprice-label">售价</span>
              <input v-model.number="item.salePrice" class="qi-in" type="number" inputmode="decimal" min="0" step="0.01" />
            </div>
          </div>

          <div v-if="item.product.mode !== 'ONE_TIME' && item.product.vas.length" class="vas-block">
            <p class="vas-title">
              增值服务 · <span>付费给我计入总额，自行购买仅单列提示</span>
            </p>
            <van-checkbox-group v-model="item.vasIds">
              <van-checkbox v-for="vas in item.product.vas" :key="vas.id" :name="vas.id!" shape="square" class="vas-item">
                {{ vas.name }} · {{ money(vas.price) }}/{{ item.product.unit }} ·
                {{ vas.payer === 'ME' ? '付费给我' : '客户自购' }}
              </van-checkbox>
            </van-checkbox-group>
          </div>
        </div>
      </div>

      <button class="btn ghost add-product-btn" type="button" @click="openProductPicker">+ 添加商品</button>
    </section>

    <!-- 金额汇总 -->
    <section class="card money-card">
      <div class="money-row"><span>商品合计</span><span class="v">{{ money(amounts.goodsAmount) }}</span></div>
      <div v-if="amounts.vasMeAmount > 0" class="money-row">
        <span>增值服务（付费给我）</span><span class="v">{{ money(amounts.vasMeAmount) }}</span>
      </div>
      <div class="money-row discount-row" :class="{ error: discountExceeded }">
        <span>优惠金额</span>
        <span class="v">
          <input v-model.number="discount" class="discount-input" type="number" inputmode="decimal" min="0" step="0.01" />
        </span>
      </div>
      <p v-if="discountExceeded" class="discount-error">优惠不能超过商品与付费增值服务合计</p>
      <div class="divider"></div>
      <div class="money-row total-row"><span>报价总额</span><span class="v">{{ money(amounts.totalAmount) }}</span></div>
      <div v-if="amounts.vasSelfAmount > 0" class="money-row muted-row">
        <span>客户自行付费预估 <small>（不计入总额）</small></span>
        <span class="v">{{ money(amounts.vasSelfAmount) }}</span>
      </div>
      <div class="money-row muted-row"><span>成本合计</span><span class="v">{{ money(amounts.costAmount) }}</span></div>
      <div class="money-row profit-row">
        <span>本单利润</span>
        <span class="v" :class="{ negative: amounts.profitAmount < 0 }">{{ money(amounts.profitAmount) }}</span>
      </div>
      <div class="divider"></div>
      <div class="fi remark-field">
        <label>报价备注（选填）</label>
        <textarea v-model="remark" maxlength="500" placeholder="报价备注（选填）"></textarea>
      </div>
      <p class="hint cost-hint">成本与利润仅内部可见，客户报价单不展示</p>
    </section>

    <button class="btn submit-btn" type="button" :disabled="submitting || previewing" @click="submit">
      {{ submitting ? '提交中…' : previewing ? '试算中…' : (editId ? '保存修改 · 覆盖原报价单' : '生成报价') }}
    </button>
  </div>

  <!-- 客户选择弹层 -->
  <div class="mask" :class="{ show: customerPicker }" @click.self="customerPicker = false">
    <div class="sheet customer-sheet">
      <div class="sheet-head">
        <h3>选择报价客户</h3>
        <button class="sheet-close" type="button" aria-label="关闭" @click="customerPicker = false">×</button>
      </div>
      <div class="hint">选择本次报价所属的客户</div>
      <div class="search">
        <van-icon name="search" />
        <input v-model="customerKeyword" type="search" placeholder="搜索名称、联系人、电话、地址" />
      </div>
      <div class="cust-list">
        <button
          v-for="customer in filteredCustomers"
          :key="customer.id"
          class="cust-option"
          :class="{ selected: customer.id === customerId }"
          type="button"
          @click="selectCustomer(customer)"
        >
          <strong>{{ customer.name }}</strong>
          <span>{{ customer.contact || '-' }} · {{ customer.phone || '-' }}</span>
          <small>{{ customer.address || '未填写地址' }}</small>
        </button>
        <div v-if="filteredCustomers.length === 0" class="empty">没有匹配客户</div>
      </div>
    </div>
  </div>

  <!-- 选品弹层 -->
  <div class="mask" :class="{ show: productPicker }" @click.self="productPicker = false">
    <div class="sheet picker-sheet">
      <div class="sheet-head">
        <h3>添加商品</h3>
        <button class="sheet-close" type="button" aria-label="关闭" @click="productPicker = false">×</button>
      </div>
      <div class="search">
        <van-icon name="search" />
        <input v-model="productKeyword" type="search" placeholder="搜索商品 / 型号" />
      </div>
      <div class="picker-body">
        <aside class="pick-cats">
          <button type="button" :class="{ on: groupId === undefined }" @click="selectGroup(undefined)">全部</button>
          <button
            v-for="group in groups"
            :key="group.id"
            type="button"
            :class="{ on: groupId === group.id }"
            @click="selectGroup(group.id)"
          >
            {{ group.name }}
            <small>{{ group.productCount }}</small>
          </button>
        </aside>
        <main class="pick-list">
          <div v-if="productLoading" class="pick-loading"><van-loading size="20px" /></div>
          <div v-for="product in products" :key="product.id" class="pick-product">
            <div class="pick-info">
              <div class="pick-name">{{ product.name }}</div>
              <div class="pick-price">{{ modeLabels[product.mode] }} · {{ money(product.price) }}/{{ product.unit }}</div>
              <div class="pick-meta">
                {{ [product.brandCn, product.model].filter(Boolean).join(' · ') || '暂无品牌型号' }}
              </div>
            </div>
            <button class="btn mini" type="button" @click="addProduct(product)">添加</button>
          </div>
          <div v-if="!productLoading && products.length === 0" class="empty">暂无在售商品</div>
        </main>
      </div>
    </div>
  </div>

  <!-- 历史报价入口弹层 -->
  <div class="mask history-mask">
    <label class="mask-hit" for="quote-history-toggle" aria-label="关闭"></label>
    <div class="sheet history-sheet">
      <h3>历史报价</h3>
      <div class="hint">查看、编辑或继续修改历史报价单</div>
      <div class="kv"><span class="k">当前模式</span><span class="v">{{ editId ? '修改报价' : '新建报价' }}</span></div>
      <div v-if="editId" class="kv"><span class="k">报价单 ID</span><span class="v">#{{ editId }}</span></div>
      <div class="kv"><span class="k">本次已选商品</span><span class="v">{{ items.length }} 项</span></div>
      <p class="hint history-tip">历史报价单列表在报价管理页展示，可查看详情或继续编辑。</p>
      <div class="actions">
        <label class="btn ghost" for="quote-history-toggle">继续编辑</label>
        <button class="btn" type="button" @click="router.push('/quotes')">进入历史报价列表</button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.quote-form-page {
  min-height: 100vh;
  padding-bottom: calc(30px + env(safe-area-inset-bottom));
}

.form-loading {
  display: flex;
  justify-content: center;
  padding: 60px 0;
}

/* 页头历史入口 */
.history-link {
  flex-shrink: 0;
  font-size: 12px;
  font-weight: 600;
  color: #fff;
  border: 1px solid rgba(255, 255, 255, 0.55);
  border-radius: 20px;
  padding: 5px 11px;
  cursor: pointer;
}

/* 客户选择卡 */
.customer-card {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 12px;
}

.customer-input {
  flex: 1;
  min-width: 0;
  padding: 10px 12px;
  border: 1px solid var(--line);
  border-radius: 10px;
  font-size: 13px;
  font-family: inherit;
  background: #f8fafc;
  color: var(--brand);
  font-weight: 600;
  outline: none;
  cursor: pointer;
  text-overflow: ellipsis;
}

.customer-input::placeholder {
  color: var(--ink3);
  font-weight: 400;
}

.customer-card .btn.mini {
  flex-shrink: 0;
  padding: 10px 12px;
}

/* 商品行 */
.items-card .empty {
  padding: 24px 0;
}

.quote-item {
  align-items: flex-start;
  gap: 8px;
  padding: 13px 0;
}

.quote-item .body {
  flex: 1;
  min-width: 0;
}

.qty-btn.remove {
  flex-shrink: 0;
  margin-top: 2px;
  border-color: var(--danger);
  color: var(--danger);
}

.item-head {
  display: flex;
  align-items: center;
  gap: 8px;
}

.item-name {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 4px;
  font-size: 13px;
  font-weight: 600;
}

.item-name .nm {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.line-sum {
  flex-shrink: 0;
  font-size: 13px;
  font-weight: 700;
  color: var(--brand);
  white-space: nowrap;
}

.item-meta {
  margin-top: 3px;
  font-size: 11px;
  color: var(--ink3);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.qprice-cols {
  grid-template-columns: auto 68px 82px;
  column-gap: 6px;
}

.qty-label,
.qprice-label {
  color: var(--ink3);
  font-size: 11px;
}

@media (max-width: 360px) {
  .qprice-cols {
    grid-template-columns: auto 52px 78px;
    column-gap: 4px;
  }

  .qty-label,
  .qprice-label {
    display: none;
  }
}

.vas-block {
  margin-top: 8px;
  padding: 8px 10px;
  border: 1px dashed var(--line);
  border-radius: 10px;
  background: #f8fafc;
}

.vas-title {
  margin: 0 0 4px;
  font-size: 10px;
  color: var(--ink3);
}

.vas-title span {
  color: var(--ink3);
}

.vas-block :deep(.van-checkbox) {
  margin: 6px 0;
  align-items: flex-start;
}

.vas-block :deep(.van-checkbox__icon) {
  margin-top: 2px;
}

.vas-block :deep(.van-checkbox__label) {
  font-size: 11px;
  line-height: 1.4;
  color: var(--ink2);
}

.add-product-btn {
  margin-top: 10px;
}

/* 金额汇总 */
.money-card .money-row {
  padding: 7px 0;
}

.discount-input {
  width: 84px;
  padding: 3px 6px;
  border: 1px solid var(--line);
  border-radius: 8px;
  font-size: 13px;
  font-family: inherit;
  text-align: right;
  background: #f8fafc;
  color: var(--danger);
  outline: none;
}

.discount-row.error .discount-input {
  border-color: var(--danger);
  background: #fef2f2;
}

.discount-error {
  margin: 0 0 4px;
  text-align: right;
  color: var(--danger);
  font-size: 11px;
}

.total-row {
  font-size: 14px;
}

.total-row .v {
  font-size: 18px;
  color: var(--brand);
}

.muted-row {
  color: var(--ink3);
  font-size: 11px;
}

.muted-row .v {
  color: var(--ink3);
  font-weight: 600;
}

.muted-row small {
  font-size: 10px;
}

.profit-row .v {
  color: var(--ok);
}

.profit-row .v.negative {
  color: var(--danger);
}

.remark-field {
  margin: 10px 0 0;
}

.remark-field textarea {
  font-size: 13px;
  height: 66px;
  resize: none;
}

.cost-hint {
  margin: 8px 0 0;
}

.submit-btn {
  margin-top: 2px;
}

.btn:disabled {
  opacity: 0.6;
}

/* 弹层通用 */
.sheet-toggle {
  position: absolute;
  width: 0;
  height: 0;
  opacity: 0;
  pointer-events: none;
}

.mask-hit {
  position: absolute;
  inset: 0;
}

.sheet {
  position: relative;
  z-index: 1;
}

.sheet-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 4px;
}

.sheet-head h3 {
  flex: 1;
  margin: 0;
}

.sheet-close {
  flex-shrink: 0;
  width: 28px;
  height: 28px;
  border: 0;
  border-radius: 50%;
  background: var(--bg);
  color: var(--ink3);
  font-size: 18px;
  line-height: 1;
  cursor: pointer;
}

.customer-sheet .search,
.picker-sheet .search {
  margin-bottom: 0;
}

/* 客户弹层 */
.cust-list {
  max-height: 55vh;
  overflow-y: auto;
  margin-top: 10px;
  padding-right: 2px;
}

.cust-option {
  display: flex;
  flex-direction: column;
  gap: 3px;
  width: 100%;
  text-align: left;
  border: 1px solid var(--line);
  background: #fff;
  border-radius: 10px;
  padding: 10px 12px;
  margin-bottom: 8px;
  font-family: inherit;
  cursor: pointer;
}

.cust-option.selected {
  border-color: var(--brand);
  background: var(--brand-soft);
}

.cust-option strong {
  font-size: 13px;
  color: var(--ink);
}

.cust-option span,
.cust-option small {
  color: var(--ink3);
  font-size: 11px;
}

/* 选品弹层 */
.picker-sheet {
  display: flex;
  flex-direction: column;
  height: 80vh;
  max-height: 80vh;
  padding-bottom: 16px;
}

.picker-body {
  display: flex;
  gap: 10px;
  flex: 1;
  min-height: 0;
  margin-top: 10px;
}

.pick-cats {
  width: 88px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
  overflow-y: auto;
  background: var(--bg);
  border-radius: 10px;
  padding: 6px;
}

.pick-cats button {
  width: 100%;
  border: 0;
  background: transparent;
  border-radius: 8px;
  padding: 9px 6px;
  font-size: 12px;
  color: var(--ink2);
  font-family: inherit;
  cursor: pointer;
  text-align: center;
}

.pick-cats button.on {
  background: var(--brand);
  color: #fff;
  font-weight: 700;
}

.pick-cats small {
  display: block;
  margin-top: 1px;
  font-size: 10px;
  opacity: 0.8;
}

.pick-list {
  flex: 1;
  min-width: 0;
  overflow-y: auto;
  padding-right: 2px;
}

.pick-loading {
  display: flex;
  justify-content: center;
  padding: 24px 0;
}

.pick-product {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 0;
  border-bottom: 1px solid var(--line);
}

.pick-product:last-child {
  border-bottom: none;
}

.pick-info {
  flex: 1;
  min-width: 0;
}

.pick-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--ink);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.pick-price {
  margin: 3px 0;
  font-size: 11px;
  color: var(--brand);
}

.pick-meta {
  font-size: 10px;
  color: var(--ink3);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.pick-product .btn.mini {
  flex-shrink: 0;
}

.pick-list .empty {
  padding: 24px 0;
}

/* 历史报价弹层 */
.sheet-toggle:checked ~ .history-mask {
  display: flex;
}

.history-tip {
  margin: 10px 0 0;
}

.actions .btn {
  flex: 1;
}
</style>
