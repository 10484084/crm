<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { clearLogs, fetchLogs } from '@/api/admin'
import { errorMessage } from '@/api/http'
import type { OperationLog } from '@/types/api'

const typeOptions = [
  { label: '全部类型', value: '' },
  { label: '账号', value: 'ACCOUNT' },
  { label: '商品', value: 'PRODUCT' },
  { label: '报价', value: 'QUOTE' },
  { label: '合同', value: 'CONTRACT' },
  { label: '系统', value: 'SYSTEM' }
]

const typeFilter = ref('')
const loading = ref(false)
const rows = ref<OperationLog[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const archiveVisible = ref(false)

const typeLabels: Record<string, string> = {
  ACCOUNT: '账号',
  PRODUCT: '商品',
  QUOTE: '报价',
  CONTRACT: '合同',
  SYSTEM: '系统'
}

async function loadLogs() {
  loading.value = true
  try {
    const result = await fetchLogs({
      type: typeFilter.value || undefined,
      page: page.value,
      size: size.value
    })
    rows.value = result.list
    total.value = result.total
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    loading.value = false
  }
}

function search() {
  page.value = 1
  loadLogs()
}

async function handleClear() {
  archiveVisible.value = false
  try {
    await clearLogs()
    ElMessage.success('操作日志已清空')
    page.value = 1
    await loadLogs()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

function formatTime(value: string) {
  return value ? new Date(value).toLocaleString('zh-CN', { hour12: false }) : '-'
}

onMounted(loadLogs)
</script>

<template>
  <div class="logs-page">
    <section v-loading="loading" class="card logs-card">
      <div class="card-head">
        <div>
          <h3>操作日志（{{ total }}）</h3>
          <p class="hint">记录关键操作的执行人、类型、对象与来源 IP，日志只增不改；归档后默认隐藏，数据库仅做标记不物理删除。</p>
        </div>
        <div class="head-actions">
          <select v-model="typeFilter" class="type-select" @change="search">
            <option v-for="item in typeOptions" :key="item.value" :value="item.value">{{ item.label }}</option>
          </select>
          <button class="btn ghost mini" type="button" @click="loadLogs">刷新</button>
          <button class="btn danger mini" type="button" @click="archiveVisible = true">归档</button>
        </div>
      </div>

      <table class="table">
        <thead>
          <tr>
            <th class="col-time">时间</th>
            <th class="col-actor">操作人</th>
            <th class="col-type">类型</th>
            <th>操作对象</th>
            <th>详情</th>
            <th class="col-ip">来源 IP</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="row in rows" :key="row.id">
            <td class="time">{{ formatTime(row.createdAt) }}</td>
            <td><b>{{ row.actorName || '系统' }}</b></td>
            <td>
              <span
                class="tag"
                :class="row.type === 'ACCOUNT' ? 'blue' : row.type === 'PRODUCT' ? 'orange' : row.type === 'QUOTE' ? 'cyan' : row.type === 'CONTRACT' ? 'green' : 'gray'"
              >
                {{ typeLabels[row.type] || row.type }}
              </span>
            </td>
            <td>{{ row.target || '—' }}</td>
            <td class="detail">{{ row.detail || '—' }}</td>
            <td class="ip">{{ row.ip || '—' }}</td>
          </tr>
          <tr v-if="!loading && rows.length === 0">
            <td colspan="6"><div class="empty">暂无操作日志</div></td>
          </tr>
        </tbody>
      </table>

      <div class="pager">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="size"
          layout="total, prev, pager, next"
          :total="total"
          @current-change="loadLogs"
        />
      </div>
    </section>

    <div v-if="archiveVisible" class="modal-mask" @click.self="archiveVisible = false">
      <div class="modal-box">
        <h3>归档操作日志</h3>
        <p class="modal-sub">归档后日志将从默认列表中隐藏且不可恢复，确定继续？归档操作本身也会留下记录。</p>
        <div class="actions">
          <button class="btn ghost" type="button" @click="archiveVisible = false">取消</button>
          <button class="btn danger" type="button" @click="handleClear">确认归档</button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.logs-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-height: 300px;
}

.logs-card {
  padding: 18px;
  margin-bottom: 0;
}

.card-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 14px;
}

.card-head h3 {
  margin: 0;
  font-size: 16px;
}

.card-head .hint {
  margin: 4px 0 0;
  max-width: 640px;
  line-height: 1.6;
}

.head-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.type-select {
  padding: 8px 12px;
  border: 1px solid var(--line);
  border-radius: 10px;
  font-size: 13px;
  font-family: inherit;
  color: var(--ink);
  background: #fff;
  cursor: pointer;
}

.type-select:focus {
  outline: none;
  border-color: var(--brand);
}

.table {
  width: 100%;
}

.col-time {
  width: 170px;
}

.col-actor {
  width: 120px;
}

.col-type {
  width: 96px;
}

.col-ip {
  width: 140px;
}

.time,
.ip {
  color: var(--ink3);
  white-space: nowrap;
}

.ip {
  font-variant-numeric: tabular-nums;
}

.detail {
  color: var(--ink2);
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.modal-sub {
  margin: -4px 0 16px;
  font-size: 12px;
  line-height: 1.7;
  color: var(--ink3);
}

.modal-box .actions .btn {
  flex: 1;
}

@media (max-width: 900px) {
  .card-head {
    flex-direction: column;
  }

  .head-actions {
    width: 100%;
  }

  .type-select {
    flex: 1;
  }
}
</style>
