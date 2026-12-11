<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'
import { fetchContracts } from '@/api/contract'
import { errorMessage } from '@/api/http'
import PageBar from '@/components/PageBar.vue'
import { useAuthStore } from '@/stores/auth'
import type { ContractStatus, ContractView } from '@/types/api'

const router = useRouter()
const auth = useAuthStore()
const status = ref('')
const keyword = ref('')
const rows = ref<ContractView[]>([])
const total = ref(0)
const loading = ref(false)
const statusTabs = [
  { value: '', label: '全部' },
  { value: 'IN_PROGRESS', label: '履约中' },
  { value: 'ACTIVE', label: '已完成' },
  { value: 'VOIDED', label: '已作废' }
]
const statusLabels: Record<ContractStatus, string> = {
  PENDING_CUSTOMER: '待客户签署',
  PENDING_SALES: '待业务员签署',
  ACTIVE: '正式成立',
  VOIDED: '已作废'
}

const visibleRows = computed(() => {
  const kw = keyword.value.trim()
  if (!kw) return rows.value
  return rows.value.filter((row) => row.customerName.includes(kw) || row.contractNo.includes(kw))
})

async function load() {
  loading.value = true
  try {
    const result = await fetchContracts({ status: status.value || undefined, page: 1, size: 100 })
    rows.value = result.list
    total.value = result.total
  } catch (error) {
    showToast(errorMessage(error))
  } finally {
    loading.value = false
  }
}

function selectStatus(value: string) {
  status.value = value
  load()
}

function money(value?: number) {
  return `¥${Number(value || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2 })}`
}

onMounted(load)
</script>

<template>
  <PageBar title="合同管理" back />
  <div class="screen contracts-page">
    <div class="sd-line">合同签署完成后自动成立，作废后不可恢复；详情内可复制签署链接。</div>

    <div class="search">
      <van-icon name="search" />
      <input v-model="keyword" type="search" placeholder="搜索客户 / 合同号" />
    </div>

    <div class="chips">
      <button
        v-for="tab in statusTabs"
        :key="tab.value"
        type="button"
        class="chip"
        :class="{ on: status === tab.value }"
        @click="selectStatus(tab.value)"
      >
        {{ tab.label }}
      </button>
    </div>

    <van-loading v-if="loading" class="loading">加载中...</van-loading>
    <template v-else>
      <div v-if="visibleRows.length" class="card contract-card">
        <div
          v-for="contract in visibleRows"
          :key="contract.id"
          class="sd-row"
          @click="router.push(`/contracts/${contract.id}`)"
        >
          <div class="ic"><van-icon name="description" /></div>
          <div class="body">
            <div class="t">
              {{ contract.customerName }}
              <span v-if="auth.isAdmin" class="owner">{{ contract.ownerName }}</span>
            </div>
            <div class="d">{{ contract.contractNo }} · 合同额 {{ money(contract.totalAmount) }}</div>
            <div class="d">{{ contract.payType ? `${contract.payType} ${money(contract.payAmount)}` : '暂不约定收款' }}</div>
            <div class="stage-flow">
              <template v-if="contract.status === 'VOIDED'">
                <span class="s on voided">已作废</span>
              </template>
              <template v-else>
                <span class="s" :class="{ on: contract.status === 'PENDING_CUSTOMER' }">待客户签署</span>
                <span class="arrow">›</span>
                <span class="s" :class="{ on: contract.status === 'PENDING_SALES' }">待业务员签署</span>
                <span class="arrow">›</span>
                <span class="s" :class="{ on: contract.status === 'ACTIVE' }">正式成立</span>
              </template>
            </div>
          </div>
          <div class="right">
            <span
              class="tag"
              :class="{ PENDING_CUSTOMER: 'orange', PENDING_SALES: 'cyan', ACTIVE: 'green', VOIDED: 'gray' }[contract.status]"
            >
              {{ statusLabels[contract.status] }}
            </span>
            <div class="amt">{{ money(contract.totalAmount) }}</div>
            <div class="ops">
              <button class="solid" type="button" @click.stop="router.push(`/contracts/${contract.id}`)">查看</button>
            </div>
          </div>
        </div>
      </div>

      <div v-else class="card empty">
        暂无合同，可从客户详情生成
        <button class="btn mini" type="button" @click="router.push('/contracts/new')">生成合同</button>
      </div>

      <p class="count">共 {{ total }} 份合同</p>
    </template>
  </div>
</template>

<style scoped>
.contracts-page {
  padding-bottom: calc(24px + env(safe-area-inset-bottom));
}

.search {
  margin-bottom: 12px;
}

.search input::placeholder {
  color: var(--ink3);
}

.chip {
  font-family: inherit;
}

.sd-line {
  background: var(--brand-soft);
  color: var(--brand);
  font-size: 11px;
  font-weight: 600;
  border-radius: 8px;
  padding: 8px 10px;
  margin-bottom: 10px;
}

.contract-card {
  padding: 2px 14px;
}

.sd-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 11px 0;
  border-bottom: 1px solid var(--line);
  cursor: pointer;
}

.sd-row:last-child {
  border-bottom: none;
}

.sd-row .ic {
  width: 38px;
  height: 38px;
  border-radius: 10px;
  background: var(--brand-soft);
  color: var(--brand);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  font-size: 18px;
}

.sd-row .body {
  flex: 1;
  min-width: 0;
}

.sd-row .t {
  font-size: 13px;
  font-weight: 600;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.sd-row .owner {
  margin-left: 4px;
  font-size: 11px;
  font-weight: 400;
  color: var(--ink3);
}

.sd-row .d {
  font-size: 11px;
  color: var(--ink3);
  margin-top: 3px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.sd-row .right {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 5px;
  flex-shrink: 0;
}

.sd-row .amt {
  font-size: 13px;
  font-weight: 700;
  color: var(--ink);
}

.sd-row .ops {
  display: flex;
  gap: 6px;
}

.sd-row .ops button {
  padding: 6px 10px;
  font-size: 11px;
  border-radius: 8px;
  border: 1px solid var(--brand);
  background: #fff;
  color: var(--brand);
  font-weight: 600;
  cursor: pointer;
  font-family: inherit;
}

.sd-row .ops button.solid {
  background: var(--brand);
  color: #fff;
}

.stage-flow {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px;
  font-size: 11px;
  color: var(--ink3);
  margin: 7px 0 0;
}

.stage-flow .s {
  padding: 3px 7px;
  border-radius: 10px;
  background: #f1f5f9;
  white-space: nowrap;
}

.stage-flow .s.on {
  background: var(--brand);
  color: #fff;
  font-weight: 700;
}

.stage-flow .s.on.voided {
  background: #f1f5f9;
  color: var(--ink3);
}

.stage-flow .arrow {
  color: #cbd5e1;
}

.loading {
  display: flex;
  justify-content: center;
  padding: 40px 0;
}

.empty .btn {
  margin: 12px auto 0;
}

.count {
  text-align: center;
  font-size: 11px;
  color: var(--ink3);
  margin: 12px 0 0;
}
</style>
