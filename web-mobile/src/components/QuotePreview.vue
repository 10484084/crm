<script setup lang="ts">
import { ref, watch } from 'vue'
import html2canvas from 'html2canvas'
import { showToast } from 'vant'
import { fetchQuote } from '@/api/quote'
import { fetchPublicCompany } from '@/api/settings'
import { errorMessage } from '@/api/http'
import type { CompanySettings, QuoteView } from '@/types/api'

const props = defineProps<{ show: boolean; quoteId?: number }>()
const emit = defineEmits<{ 'update:show': [value: boolean] }>()
const quote = ref<QuoteView | null>(null)
const loading = ref(false)
const paper = ref<HTMLElement>()
const exporting = ref(false)
const imageUrl = ref('')
const company = ref<CompanySettings>({ name: '淄博安付信息技术有限公司', phone: '18653302264' })

async function load() {
  if (!props.quoteId) return
  loading.value = true
  quote.value = null
  try {
    const [quoteResult, companyResult] = await Promise.all([
      fetchQuote(props.quoteId),
      fetchPublicCompany().catch(() => null)
    ])
    quote.value = quoteResult
    if (companyResult) company.value = companyResult
  } catch (error) {
    showToast(errorMessage(error))
    emit('update:show', false)
  } finally {
    loading.value = false
  }
}

function money(value?: number) {
  return `¥${Number(value || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2 })}`
}

function date(value?: string) {
  return value ? new Date(value).toLocaleDateString('zh-CN') : '-'
}

async function exportImage() {
  if (!paper.value) return
  exporting.value = true
  try {
    const canvas = await html2canvas(paper.value, { scale: 2, backgroundColor: '#ffffff', useCORS: true })
    imageUrl.value = canvas.toDataURL('image/png')
  } catch {
    showToast('图片生成失败，请重试')
  } finally {
    exporting.value = false
  }
}

function download() {
  if (!imageUrl.value || !quote.value) return
  const link = document.createElement('a')
  link.href = imageUrl.value
  link.download = `${quote.value.quoteNo}.png`
  link.click()
}

watch(() => props.show, (show) => {
  if (show) {
    imageUrl.value = ''
    load()
  }
}, { immediate: true })
</script>

<template>
  <van-popup
    :show="show"
    position="bottom"
    round
    class="quote-preview"
    @update:show="emit('update:show', $event)"
  >
    <div class="preview-head">
      <strong>报价单预览</strong>
      <van-icon name="cross" @click="emit('update:show', false)" />
    </div>
    <div class="preview-body">
      <van-loading v-if="loading" class="loading">加载中...</van-loading>
      <div v-else-if="quote" ref="paper" class="quote-paper">
        <div class="brand-row">
          <span class="logo">安</span>
          <div><strong>{{ company.name }}</strong><small>ANFU CRM · 产品报价 · {{ company.phone }}</small></div>
        </div>
        <h2>产品报价单</h2>
        <div class="quote-meta">
          <span>单号：{{ quote.quoteNo }}</span><span>日期：{{ date(quote.createdAt) }}</span>
          <span>客户：{{ quote.customerName }}</span><span>业务员：{{ quote.ownerName || '-' }}</span>
        </div>
        <table>
          <thead><tr><th>商品</th><th>数量</th><th>单价</th><th>小计</th></tr></thead>
          <tbody>
            <tr v-for="item in quote.items" :key="item.id">
              <td>{{ item.productName }}<small>{{ [item.brand, item.model].filter(Boolean).join(' · ') }}</small></td>
              <td>{{ item.qty }} {{ item.unit }}</td>
              <td>{{ money(item.salePrice) }}</td>
              <td>{{ money(item.lineAmount) }}</td>
            </tr>
          </tbody>
        </table>
        <div v-for="item in quote.items" :key="`vas-${item.id}`" class="vas-lines">
          <p v-for="vas in item.vas" :key="vas.id">
            <span>{{ item.productName }} · {{ vas.name }}（{{ vas.payer === 'ME' ? '付费给我' : '客户自购' }}）</span>
            <strong>{{ money(vas.amount) }}</strong>
          </p>
        </div>
        <div class="money-list">
          <p><span>商品合计</span><strong>{{ money(quote.goodsAmount) }}</strong></p>
          <p v-if="quote.vasMeAmount > 0"><span>增值服务（付费给我）</span><strong>{{ money(quote.vasMeAmount) }}</strong></p>
          <p v-if="quote.discountAmount > 0"><span>优惠金额</span><strong>-{{ money(quote.discountAmount) }}</strong></p>
          <p class="grand-total"><span>报价总额</span><strong>{{ money(quote.totalAmount) }}</strong></p>
          <p v-if="quote.vasSelfAmount > 0" class="self"><span>客户自行付费预估（不计入）</span><strong>{{ money(quote.vasSelfAmount) }}</strong></p>
        </div>
        <p v-if="quote.remark" class="remark">备注：{{ quote.remark }}</p>
        <p class="quote-note">本报价为双方签约依据之一，最终以正式合同为准。感谢您的信任。</p>
      </div>
    </div>
    <div class="preview-actions">
      <van-button block round plain @click="showToast('可通过生成图片后长按保存或转发给客户')">转发给客户</van-button>
      <van-button block round type="primary" :loading="exporting" @click="exportImage">生成图片</van-button>
    </div>
    <van-popup :show="Boolean(imageUrl)" position="center" round class="image-popup" @update:show="imageUrl = ''">
      <img v-if="imageUrl" :src="imageUrl" alt="报价单图片" />
      <p>手机端可长按图片保存或转发</p>
      <van-button size="small" type="primary" plain @click="download">下载 PNG</van-button>
    </van-popup>
  </van-popup>
</template>

<style scoped>
.quote-preview {
  height: 94vh;
  background: #f5f7fa;
}

.preview-head {
  height: 52px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 18px;
  background: #fff;
}

.preview-body {
  height: calc(94vh - 126px);
  overflow-y: auto;
  padding: 14px;
}

.loading {
  display: flex;
  justify-content: center;
  padding-top: 60px;
}

.quote-paper {
  background: #fff;
  padding: 22px 16px;
  color: #172033;
  font-size: 12px;
}

.brand-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.logo {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  display: grid;
  place-items: center;
  color: #fff;
  background: #eb5e17;
  font-size: 18px;
  font-weight: 700;
}

.brand-row strong,
.brand-row small {
  display: block;
}

.brand-row small {
  color: #94a3b8;
  margin-top: 3px;
}

.quote-paper h2 {
  text-align: center;
  letter-spacing: 4px;
  margin: 24px 0 14px;
}

.quote-meta {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 6px;
  color: #64748b;
  margin-bottom: 14px;
}

table {
  width: 100%;
  border-collapse: collapse;
  font-size: 11px;
}

th,
td {
  border: 1px solid #e2e8f0;
  padding: 8px 5px;
  text-align: right;
}

th:first-child,
td:first-child {
  text-align: left;
}

td small {
  display: block;
  color: #94a3b8;
}

.vas-lines p,
.money-list p {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  margin: 7px 0;
}

.vas-lines {
  color: #64748b;
  font-size: 11px;
}

.money-list {
  margin-top: 14px;
  border-top: 1px solid #e2e8f0;
  padding-top: 8px;
}

.grand-total {
  color: #eb5e17;
  font-size: 17px;
}

.self {
  color: #94a3b8;
  font-size: 11px;
}

.remark,
.quote-note {
  line-height: 1.7;
  color: #64748b;
}

.quote-note {
  text-align: center;
  margin-top: 22px;
  font-size: 11px;
}

.preview-actions {
  height: 74px;
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
  padding: 10px 14px;
  background: #fff;
}

.image-popup {
  width: 88vw;
  max-height: 90vh;
  padding: 12px;
  text-align: center;
}

.image-popup img {
  display: block;
  max-width: 100%;
  max-height: 72vh;
  margin: auto;
}

.image-popup p {
  font-size: 11px;
  color: #64748b;
}
</style>
