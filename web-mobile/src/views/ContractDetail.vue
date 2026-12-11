<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showConfirmDialog, showToast } from 'vant'
import { createSignLink, fetchContract, salesSignContract, voidContract } from '@/api/contract'
import { errorMessage } from '@/api/http'
import ContractDocument from '@/components/ContractDocument.vue'
import PageBar from '@/components/PageBar.vue'
import SignaturePad from '@/components/SignaturePad.vue'
import type { ContractView } from '@/types/api'

const route = useRoute()
const router = useRouter()
const id = Number(route.params.id)
const contract = ref<ContractView | null>(null)
const loading = ref(true)
const showLink = ref(false)
const shareLink = ref('')
const linkLoading = ref(false)
const showSalesSign = ref(false)
const signaturePad = ref<InstanceType<typeof SignaturePad>>()
const signing = ref(false)
const showVoid = ref(false)
const voidReason = ref('客户取消订单')
const voidMemo = ref('')
const voiding = ref(false)

const statusLabels: Record<string, string> = {
  PENDING_CUSTOMER: '待客户签署',
  PENDING_SALES: '待业务员签署',
  ACTIVE: '正式成立',
  VOIDED: '已作废'
}
const currentStep = computed(() => {
  if (!contract.value || contract.value.status === 'VOIDED') return -1
  return ['PENDING_CUSTOMER', 'PENDING_SALES', 'ACTIVE'].indexOf(contract.value.status)
})

async function load() {
  loading.value = true
  try {
    contract.value = await fetchContract(id)
  } catch (error) {
    showToast(errorMessage(error))
    router.replace('/contracts')
  } finally {
    loading.value = false
  }
}

function money(value?: number) {
  return `¥${Number(value || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2 })}`
}

function formatTime(value?: string) {
  return value ? new Date(value).toLocaleString('zh-CN', { hour12: false }) : '-'
}

async function prepareLink() {
  if (!contract.value) return ''
  linkLoading.value = true
  try {
    const result = await createSignLink(contract.value.id)
    shareLink.value = `${window.location.origin}/?sign=${encodeURIComponent(result.contractNo)}&code=${encodeURIComponent(result.code)}`
    return shareLink.value
  } catch (error) {
    showToast(errorMessage(error))
    return ''
  } finally {
    linkLoading.value = false
  }
}

async function openLink() {
  if (await prepareLink()) showLink.value = true
}

function selectLink(event: Event) {
  ;(event.target as HTMLTextAreaElement).select()
}

async function copyLink() {
  try {
    await navigator.clipboard.writeText(shareLink.value)
    showToast('签署链接已复制，发给客户即可')
  } catch {
    showToast('请长按链接手动复制')
  }
}

async function simulateClientSign() {
  const link = await prepareLink()
  if (!link) return
  const url = new URL(link)
  router.push({ path: '/sign', query: { sign: url.searchParams.get('sign'), code: url.searchParams.get('code') } })
}

async function confirmSalesSign() {
  if (!contract.value || !signaturePad.value) return
  if (signaturePad.value.isEmpty()) {
    showToast('请先签字 / 盖章')
    return
  }
  signing.value = true
  try {
    const result = await salesSignContract(contract.value.id, signaturePad.value.getDataUrl())
    showToast(result.message)
    showSalesSign.value = false
    await load()
  } catch (error) {
    showToast(errorMessage(error))
  } finally {
    signing.value = false
  }
}

async function confirmVoid() {
  if (!contract.value) return
  try {
    await showConfirmDialog({ title: '确认作废合同', message: '作废后不可恢复，客户将回退为跟进中。' })
  } catch {
    return
  }
  voiding.value = true
  try {
    await voidContract(contract.value.id, voidReason.value, voidMemo.value.trim() || undefined)
    showToast('合同已作废')
    showVoid.value = false
    await load()
  } catch (error) {
    showToast(errorMessage(error))
  } finally {
    voiding.value = false
  }
}

onMounted(load)
</script>

<template>
  <PageBar title="合同详情" back />

  <div class="screen contract-detail">
    <div v-if="loading" class="loading">
      <van-loading size="24px">加载中...</van-loading>
    </div>

    <template v-else-if="contract">
      <!-- 合同概览 -->
      <section class="card">
        <div class="ct-top">
          <div class="ct-title">{{ contract.contractNo }}</div>
          <span
            class="tag"
            :class="{
              green: contract.status === 'ACTIVE',
              cyan: contract.status === 'PENDING_SALES',
              orange: contract.status === 'PENDING_CUSTOMER',
              gray: contract.status === 'VOIDED'
            }"
          >{{ statusLabels[contract.status] }}</span>
        </div>
        <div class="divider"></div>
        <div class="kv"><span class="k">客户</span><span class="v">{{ contract.customerName }}</span></div>
        <div class="kv"><span class="k">归属人</span><span class="v">{{ contract.ownerName || '-' }}</span></div>
        <div class="kv"><span class="k">来源报价</span><span class="v">{{ contract.quoteNo || '-' }}</span></div>
        <div class="kv"><span class="k">合同总额</span><span class="v brand">{{ money(contract.totalAmount) }}</span></div>
        <div class="kv"><span class="k">签约人</span><span class="v">{{ contract.signerName }} · {{ contract.signerPhone }}</span></div>
        <div class="kv"><span class="k">约定收款</span><span class="v">{{ contract.payType ? `${contract.payType} ${money(contract.payAmount)}` : '暂不约定' }}</span></div>
        <div class="kv"><span class="k">签订日期</span><span class="v">{{ formatTime(contract.createdAt) }}</span></div>
        <div v-if="contract.salesSignedAt" class="kv"><span class="k">成立时间</span><span class="v">{{ formatTime(contract.salesSignedAt) }}</span></div>
      </section>

      <!-- 状态阶段条 -->
      <section class="card">
        <div class="sec-title">签署进度</div>
        <div class="stage-flow">
          <span class="s" :class="{ on: currentStep === 0, done: currentStep > 0 }">{{ currentStep > 0 ? '✓ ' : '' }}待客户签署</span>
          <span class="arrow">›</span>
          <span class="s" :class="{ on: currentStep === 1, done: currentStep > 1 }">{{ currentStep > 1 ? '✓ ' : '' }}待业务员签署</span>
          <span class="arrow">›</span>
          <span
            class="s"
            :class="{ on: currentStep === 2, voided: contract.status === 'VOIDED' }"
          >{{ contract.status === 'VOIDED' ? '已作废' : '正式成立' }}</span>
        </div>
        <p class="hint">安装时间与付款事宜以双方微信约定及通知为准，系统不做跟踪。</p>
      </section>

      <div v-if="contract.status === 'ACTIVE'" class="ct-line">✓ 合同已正式成立，本单计入业绩 {{ money(contract.totalAmount) }}</div>
      <div v-if="contract.status === 'VOIDED'" class="ct-line void-line">
        该合同已作废（{{ contract.voidedByName }} · {{ formatTime(contract.voidedAt) }}）<br />作废原因：{{ contract.voidReason }}
      </div>

      <!-- 合同正文 -->
      <section class="card">
        <div class="sec-title">合同正文 <span class="more">成本价不对客户展示</span></div>
        <div class="ct-wrap">
          <div class="ct-doc">
            <ContractDocument :contract="contract" />
          </div>
        </div>
      </section>

      <!-- 签署留档 -->
      <section v-if="contract.signatures.length" class="card">
        <div class="sec-title">签署留档</div>
        <div v-for="signature in contract.signatures" :key="signature.role" class="sign-item">
          <div class="hint">{{ signature.role === 'CUSTOMER' ? '乙方客户签名' : '甲方业务员签名' }} · {{ formatTime(signature.signedAt) }}</div>
          <img :src="signature.signatureUrl" :alt="signature.role === 'CUSTOMER' ? '客户签名' : '业务员签名'" />
        </div>
      </section>

      <!-- 操作 -->
      <div class="actions page-actions">
        <template v-if="contract.status === 'PENDING_CUSTOMER'">
          <button class="btn" type="button" :disabled="linkLoading" @click="openLink">
            {{ linkLoading ? '生成中...' : '生成客户签署链接' }}
          </button>
          <button class="btn ghost" type="button" :disabled="linkLoading" @click="simulateClientSign">模拟客户签署</button>
        </template>
        <template v-else-if="contract.status === 'PENDING_SALES'">
          <div class="hint wait-tip">客户已签署，等待我方（业务员）签署</div>
          <button class="btn" type="button" @click="showSalesSign = true">业务员签署</button>
        </template>
        <button v-if="contract.status !== 'VOIDED'" class="btn danger" type="button" @click="showVoid = true">作废合同</button>
      </div>
    </template>
  </div>

  <!-- 客户签署链接 -->
  <div class="mask" :class="{ show: showLink }" @click.self="showLink = false">
    <div class="sheet">
      <h3>客户签署链接</h3>
      <div class="hint">复制该链接发给客户，客户手机打开即可核对并签署；签署后转为待业务员签署，合同仍未成立。</div>
      <div class="fi">
        <label>签署链接</label>
        <textarea class="link-box" readonly :value="shareLink" @click="selectLink" />
      </div>
      <div class="actions">
        <button class="btn ghost" type="button" @click="showLink = false">关闭</button>
        <button class="btn" type="button" @click="copyLink">复制链接</button>
      </div>
    </div>
  </div>

  <!-- 业务员签署 -->
  <div class="mask" :class="{ show: showSalesSign }" @click.self="showSalesSign = false">
    <div class="sheet">
      <h3>业务员签署</h3>
      <div class="hint">合同 {{ contract?.contractNo }} · 请在下方签字或盖章，确认后合同正式成立。</div>
      <SignaturePad ref="signaturePad" />
      <div class="sign-tools">
        <button class="link-btn" type="button" @click="signaturePad?.clear()">清除重签</button>
      </div>
      <div class="actions">
        <button class="btn ghost" type="button" @click="showSalesSign = false">取消</button>
        <button class="btn" type="button" :disabled="signing" @click="confirmSalesSign">{{ signing ? '签署中...' : '确认签署' }}</button>
      </div>
    </div>
  </div>

  <!-- 作废合同 -->
  <div class="mask" :class="{ show: showVoid }" @click.self="showVoid = false">
    <div class="sheet">
      <h3>作废合同</h3>
      <div class="hint">合同 {{ contract?.contractNo }} · 作废后不可恢复，客户将回退为跟进中。</div>
      <div class="fi">
        <label>作废原因</label>
        <select v-model="voidReason">
          <option>客户取消订单</option>
          <option>金额/条款需重签</option>
          <option>重复生成</option>
          <option>客户信息填错</option>
          <option>其他</option>
        </select>
      </div>
      <div class="fi">
        <label>补充说明（选填）</label>
        <textarea v-model="voidMemo" maxlength="200" placeholder="补充说明（选填）" />
      </div>
      <div class="actions">
        <button class="btn ghost" type="button" @click="showVoid = false">取消</button>
        <button class="btn danger" type="button" :disabled="voiding" @click="confirmVoid">{{ voiding ? '作废中...' : '确认作废' }}</button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.contract-detail { min-height: 100vh; padding-bottom: 30px; }
.loading { display: flex; justify-content: center; padding-top: 80px; }

.ct-top { display: flex; justify-content: space-between; align-items: center; gap: 10px; }
.ct-title { font-size: 16px; font-weight: 800; color: var(--ink); word-break: break-all; }
.ct-top .tag { flex-shrink: 0; }
.kv .v.brand { color: var(--brand); font-weight: 700; }

.stage-flow { margin: 2px 0 6px; }
.stage-flow .arrow { color: var(--line); font-style: normal; font-size: 13px; }
.stage-flow .s.done { background: var(--brand-soft); color: var(--brand); }
.stage-flow .s.voided { background: #fee2e2; color: var(--danger); font-weight: 700; }
.card .hint { margin: 8px 0 0; }

.ct-line { margin-bottom: 12px; line-height: 1.7; }
.ct-line.void-line { background: #f1f5f9; color: var(--ink2); }

.ct-wrap { margin-bottom: 0; }
.ct-wrap .ct-doc { padding: 14px; }
.ct-wrap .ct-doc :deep(.contract-doc) {
  padding: 0;
  background: transparent;
  box-shadow: none;
  font-size: 11px;
  line-height: 1.7;
  color: var(--ink2);
}
.ct-wrap .ct-doc :deep(.contract-doc h1) { margin: 0; font-size: 16px; letter-spacing: 2px; }
.ct-wrap .ct-doc :deep(.contract-no) { margin: 4px 0 12px; font-size: 10px; color: var(--ink3); }
.ct-wrap .ct-doc :deep(.contract-doc h2) {
  margin: 12px 0 4px;
  padding-left: 8px;
  border-left: 3px solid var(--brand);
  font-size: 11px;
  font-weight: 700;
  color: var(--ink);
}
.ct-wrap .ct-doc :deep(.party) { margin: 3px 0; padding-top: 0; border-top: 0; }
.ct-wrap .ct-doc :deep(.party p),
.ct-wrap .ct-doc :deep(.paragraph) { margin: 4px 0; }
.ct-wrap .ct-doc :deep(table) { font-size: 10px; }
.ct-wrap .ct-doc :deep(th) { background: var(--brand-soft); color: var(--ink2); font-weight: 600; }
.ct-wrap .ct-doc :deep(th),
.ct-wrap .ct-doc :deep(td) { padding: 5px 4px; }
.ct-wrap .ct-doc :deep(.amounts p) { margin: 4px 0; padding: 4px 0; }
.ct-wrap .ct-doc :deep(.amounts .total) { font-size: 13px; }
.ct-wrap .ct-doc :deep(.signatures) { margin-top: 16px; padding-top: 10px; }
.ct-wrap .ct-doc :deep(.privacy-note) { margin-top: 10px; }

.sign-item + .sign-item { margin-top: 12px; }
.sign-item img {
  display: block;
  margin-top: 6px;
  width: 180px;
  height: 70px;
  object-fit: contain;
  border: 1px dashed var(--line);
  border-radius: 8px;
  background: #fff;
}

.actions.page-actions { display: flex; flex-direction: column; gap: 8px; margin-top: 14px; }
.page-actions .btn { margin-top: 0; }
.btn:disabled { opacity: 0.45; cursor: not-allowed; }
.wait-tip { text-align: center; }

.sign-tools { text-align: right; margin-top: 6px; }
.link-btn { border: 0; background: transparent; color: var(--brand); font-size: 12px; font-family: inherit; }
.link-box { height: 84px; font-size: 11px; line-height: 1.6; word-break: break-all; }
</style>
