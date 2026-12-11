<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { fetchDashboard } from '@/api/admin'
import { errorMessage } from '@/api/http'
import type { AdminDashboard } from '@/types/api'

const loading = ref(false)
const dashboard = ref<AdminDashboard>({
  metrics: { signedAmount: 0, signedCustomers: 0, followingCustomers: 0, pendingQuotes: 0, totalQuotes: 0, pendingContracts: 0 },
  performance: []
})
const updatedAt = ref('')

const maxAmount = computed(() => Math.max(...dashboard.value.performance.map(item => Number(item.amount)), 1))
const totalContracts = computed(() => dashboard.value.performance.reduce((sum, item) => sum + item.contractCount, 0))

function money(value: number) {
  return `¥${Number(value || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2 })}`
}

async function load() {
  loading.value = true
  try {
    dashboard.value = await fetchDashboard()
    updatedAt.value = new Date().toLocaleTimeString('zh-CN', { hour12: false })
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <div v-loading="loading" class="dashboard">
    <div class="dash-top">
      <p class="dash-hint">仅正式成立合同计入业绩，作废合同自动排除。</p>
      <div class="refresh">
        <span v-if="updatedAt">更新于 {{ updatedAt }}</span>
        <button class="btn ghost mini" type="button" @click="load">
          <el-icon><Refresh /></el-icon>
          <span>刷新</span>
        </button>
      </div>
    </div>

    <div class="stats">
      <div class="stat">
        <div class="n brand">{{ money(dashboard.metrics.signedAmount) }}</div>
        <div class="l">已签合同总额</div>
        <div class="t">{{ totalContracts }} 份已成立</div>
      </div>
      <div class="stat">
        <div class="n">{{ dashboard.metrics.signedCustomers }}</div>
        <div class="l">已签约客户</div>
        <div class="t">跟进中 {{ dashboard.metrics.followingCustomers }} 家</div>
      </div>
      <div class="stat">
        <div class="n">{{ dashboard.metrics.pendingQuotes }}</div>
        <div class="l">待成单报价</div>
        <div class="t">共 {{ dashboard.metrics.totalQuotes }} 份报价单</div>
      </div>
      <div class="stat">
        <div class="n">{{ dashboard.metrics.pendingContracts }}</div>
        <div class="l">待签署合同</div>
        <div class="t">待客户签 / 待业务员签</div>
      </div>
    </div>

    <div class="dash-grid">
      <div class="card chart-card">
        <div class="card-head">
          <h3>各业务员业绩</h3>
          <span class="tag green">正式成立</span>
        </div>
        <div v-if="dashboard.performance.length === 0" class="empty">暂无业务员数据</div>
        <div v-else class="bars">
          <div v-for="item in dashboard.performance" :key="item.ownerId" class="bar">
            <div
              class="col"
              :style="{ height: `${Math.max(4, Number(item.amount) / maxAmount * 100)}%` }"
              :title="`${item.ownerName} · 签约 ${item.contractCount} 单 · ${money(item.amount)}`"
            >
              <span>{{ Number(item.amount) ? `${(Number(item.amount) / 10000).toFixed(1)}万` : '0' }}</span>
            </div>
            <div class="bl">{{ item.ownerName }}</div>
          </div>
        </div>
      </div>

      <div class="card table-card">
        <div class="card-head">
          <h3>业绩明细</h3>
          <span class="head-note">按签单额降序</span>
        </div>
        <table>
          <thead>
            <tr>
              <th>业务员</th>
              <th>签约单数</th>
              <th>签单额</th>
              <th>占比</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="item in dashboard.performance" :key="item.ownerId">
              <td><b>{{ item.ownerName }}</b></td>
              <td><span class="tag green">{{ item.contractCount }} 单</span></td>
              <td class="amount">{{ money(item.amount) }}</td>
              <td>{{ Number(item.percentage).toFixed(2) }}%</td>
            </tr>
            <tr v-if="dashboard.performance.length === 0">
              <td colspan="4" class="empty">暂无业绩数据</td>
            </tr>
            <tr v-else class="total-row">
              <td><b>合计</b></td>
              <td><span class="tag orange">{{ totalContracts }} 单</span></td>
              <td class="amount"><b>{{ money(dashboard.metrics.signedAmount) }}</b></td>
              <td>100%</td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  </div>
</template>

<style scoped>
.dashboard { display: flex; flex-direction: column; gap: 16px; min-height: 300px; }
.dash-top { display: flex; align-items: center; justify-content: space-between; gap: 16px; flex-wrap: wrap; }
.dash-hint { margin: 0; font-size: 12px; color: var(--ink3); }
.refresh { display: flex; align-items: center; gap: 12px; color: var(--ink3); font-size: 12px; }
.refresh .btn { display: inline-flex; align-items: center; gap: 6px; }

.dash-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; }
.dash-grid .card { margin-bottom: 0; }
.card-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-bottom: 16px; }
.card-head h3 { margin: 0; }
.head-note { font-size: 11px; color: var(--ink3); }

.stat .n.brand { color: var(--brand); }
.chart-card .bars { min-height: 150px; }
.chart-card .bar .col { min-height: 4px; }
.chart-card .bar .bl { max-width: 100%; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.table-card th, .table-card td { white-space: nowrap; }
.table-card .amount { color: var(--brand); font-weight: 700; }
.total-row td { background: #fbf7f3; }
.total-row:hover td { background: #fbf7f3; }
.total-row .amount { color: var(--brand); }

@media (max-width: 1100px) {
  .stats { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .dash-grid { grid-template-columns: 1fr; }
}
</style>
