<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showToast } from 'vant'
import { fetchCustomers } from '@/api/business'
import { fetchLatestQuote } from '@/api/quote'
import { createContract } from '@/api/contract'
import { errorMessage } from '@/api/http'
import type { CustomerView, QuoteView } from '@/types/api'

const route = useRoute()
const router = useRouter()
const customers = ref<CustomerView[]>([])
const customerId = ref<number>()
const quote = ref<QuoteView | null>(null)
const loading = ref(true)
const quoteLoading = ref(false)
const submitting = ref(false)
const form = reactive({
  signerName: '',
  signerIdCard: '',
  signerPhone: '',
  signerAddress: '',
  payType: '定金' as '定金' | '全款' | '暂不约定',
  payAmount: 0
})

const customer = computed(() => customers.value.find(item => item.id === customerId.value))
const quoteTotal = computed(() => Number(quote.value?.totalAmount || 0))

async function loadQuote() {
  if (!customerId.value) return
  quoteLoading.value = true
  quote.value = null
  try {
    quote.value = await fetchLatestQuote(customerId.value)
    syncPayAmount()
  } catch (error) {
    showToast(errorMessage(error))
  } finally {
    quoteLoading.value = false
  }
}

function selectCustomer() {
  const selected = customer.value
  form.signerName = selected?.contact || ''
  form.signerPhone = selected?.phone || ''
  form.signerAddress = [selected?.province, selected?.city, selected?.district, selected?.address].filter(Boolean).join('')
  loadQuote()
}

function syncPayAmount() {
  if (form.payType === '暂不约定') {
    form.payAmount = 0
  } else if (form.payType === '全款') {
    form.payAmount = quoteTotal.value
  } else {
    form.payAmount = Number((quoteTotal.value * 0.3).toFixed(2))
  }
}

watch(() => form.payType, syncPayAmount)

async function submit() {
  if (!customerId.value || !quote.value) {
    showToast('合同必须基于报价生成')
    return
  }
  if (!form.signerName.trim()) return showToast('请填写签约人姓名')
  if (!/^\d{17}[\dXx]$/.test(form.signerIdCard)) return showToast('身份证号需为 18 位')
  if (!/^1\d{10}$/.test(form.signerPhone)) return showToast('手机号需为 11 位')
  if (!form.signerAddress.trim()) return showToast('请填写地址')
  if (form.payType !== '暂不约定' && (form.payAmount < 0 || form.payAmount > quoteTotal.value)) return showToast('收款金额不能为负或超过合同总额')
  submitting.value = true
  try {
    const contract = await createContract({
      customerId: customerId.value,
      signerName: form.signerName.trim(),
      signerIdCard: form.signerIdCard.trim(),
      signerPhone: form.signerPhone.trim(),
      signerAddress: form.signerAddress.trim(),
      payType: form.payType,
      payAmount: form.payType === '暂不约定' ? undefined : Number(form.payAmount)
    })
    showToast(`合同 ${contract.contractNo} 已生成`)
    router.replace(`/contracts/${contract.id}`)
  } catch (error) {
    showToast(errorMessage(error))
  } finally {
    submitting.value = false
  }
}

function money(value?: number) {
  return `¥${Number(value || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2 })}`
}

onMounted(async () => {
  loading.value = true
  try {
    customers.value = (await fetchCustomers({ page: 1, size: 100 })).list
    const requestedId = Number(route.query.customerId)
    customerId.value = customers.value.some(item => item.id === requestedId) ? requestedId : customers.value[0]?.id
    selectCustomer()
  } catch (error) {
    showToast(errorMessage(error))
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <div class="contract-create">
    <header class="appbar">
      <button class="back" type="button" aria-label="返回" @click="router.back()">‹</button>
      <div class="title">生成合同</div>
    </header>

    <div class="screen">
      <div v-if="loading" class="loading">
        <van-loading size="24px">加载中...</van-loading>
      </div>

      <template v-else>
        <section class="card">
          <div class="sec-title">客户信息</div>
          <div class="fi">
            <label>签约客户</label>
            <select v-model="customerId" @change="selectCustomer">
              <option v-for="item in customers" :key="item.id" :value="item.id">{{ item.name }}</option>
            </select>
          </div>
        </section>

        <div v-if="!customers.length" class="card">
          <div class="empty">暂无客户，请先新建客户</div>
          <button class="btn" type="button" @click="router.push('/customers?create=1')">新建客户</button>
        </div>

        <template v-else>
          <section v-if="quote" class="card">
            <div class="sec-title">报价明细 <span class="more">{{ quote.quoteNo }}</span></div>
            <div v-for="item in quote.items" :key="item.id" class="kv">
              <span class="k">{{ item.productName }} × {{ item.qty }}</span>
              <span class="v">{{ money(item.lineAmount) }}</span>
            </div>
            <div v-if="quote.vasMeAmount > 0" class="kv">
              <span class="k">增值服务（付费给我）</span>
              <span class="v">{{ money(quote.vasMeAmount) }}</span>
            </div>
            <div v-if="quote.discountAmount > 0" class="kv">
              <span class="k">优惠</span>
              <span class="v">-{{ money(quote.discountAmount) }}</span>
            </div>
            <div class="divider" />
            <div class="kv total-row">
              <span class="k">报价总额</span>
              <span class="v brand">{{ money(quote.totalAmount) }}</span>
            </div>
          </section>

          <section v-else-if="quoteLoading" class="card">
            <div class="empty">正在调取最后一次报价…</div>
          </section>

          <section v-else class="card">
            <div class="empty">合同必须基于报价生成</div>
            <p class="hint center">客户「{{ customer?.name }}」还没有报价单，请先创建报价。</p>
            <button class="btn ghost" type="button" @click="router.push(`/quotes/new?customerId=${customerId}`)">去建报价单</button>
          </section>

          <section class="card">
            <div class="sec-title">签约人信息</div>
            <div class="fi">
              <label>签约人 *</label>
              <input v-model="form.signerName" placeholder="与身份证一致" />
            </div>
            <div class="fi">
              <label>身份证号 *</label>
              <input v-model="form.signerIdCard" maxlength="18" placeholder="18 位身份证号" />
            </div>
            <div class="fi">
              <label>手机号 *</label>
              <input v-model="form.signerPhone" type="tel" maxlength="11" placeholder="11 位手机号" />
            </div>
            <div class="fi">
              <label>地址 *</label>
              <textarea v-model="form.signerAddress" rows="2" placeholder="合同送达地址" />
            </div>
            <div class="fi">
              <label>收款类型</label>
              <select v-model="form.payType">
                <option>定金</option>
                <option>全款</option>
                <option>暂不约定</option>
              </select>
            </div>
            <div class="fi">
              <label>约定金额</label>
              <input v-model.number="form.payAmount" type="number" :disabled="form.payType === '暂不约定'" placeholder="元" />
            </div>
          </section>

          <section class="card">
            <div class="sec-title">金额</div>
            <div class="kv">
              <span class="k">合同总额</span>
              <span class="v">{{ money(quoteTotal) }}</span>
            </div>
            <div class="kv">
              <span class="k">约定收款</span>
              <span class="v brand">{{ form.payType === '暂不约定' ? '暂不约定' : `${form.payType} ${money(form.payAmount)}` }}</span>
            </div>
          </section>

          <p class="hint offline-tip">安装时间与付款事宜由业务与客户微信约定及通知，系统不做跟踪。</p>

          <button class="btn" type="button" :disabled="!quote || submitting" @click="submit">
            {{ submitting ? '生成中…' : '生成合同' }}
          </button>
        </template>
      </template>
    </div>
  </div>
</template>

<style scoped>
.contract-create {
  --ink2: var(--ink-2);
  --ink3: var(--ink-3);
  min-height: 100vh;
  padding-bottom: 28px;
  background: var(--bg);
}

.loading {
  display: flex;
  justify-content: center;
  padding: 60px 0;
}

.sec-title {
  margin: 0 0 10px;
}

.kv .v.brand {
  color: var(--brand);
  font-weight: 700;
}

.total-row .k {
  color: var(--ink-2);
  font-weight: 700;
}

.total-row .v {
  font-size: 16px;
  font-weight: 800;
}

.hint.center {
  text-align: center;
  margin: 0 0 10px;
}

.offline-tip {
  margin: 2px 2px 12px;
  padding: 10px 12px;
  background: #f8fafc;
  border-radius: 8px;
}

.btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}
</style>
