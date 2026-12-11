<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox, type UploadFile } from 'element-plus'
import { Download, Refresh, Search, UploadFilled } from '@element-plus/icons-vue'
import {
  assignLead,
  batchAssignLeads,
  confirmLeadImport,
  downloadLeadTemplate,
  fetchAdminLeads,
  fetchLeadDistricts,
  previewLeadImport
} from '@/api/business'
import { fetchSalesOptions } from '@/api/admin'
import { errorMessage } from '@/api/http'
import type { ImportPreview, LeadView, UserView } from '@/types/api'

const keyword = ref('')
const district = ref('')
const page = ref(1)
const size = ref(20)
const total = ref(0)
const rows = ref<LeadView[]>([])
const loading = ref(false)
const selected = ref<LeadView[]>([])
const districts = ref<string[]>([])
const salesOptions = ref<UserView[]>([])

async function loadLeads() {
  loading.value = true
  try {
    const result = await fetchAdminLeads({
      keyword: keyword.value.trim() || undefined,
      district: district.value || undefined,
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

async function loadOptions() {
  try {
    districts.value = await fetchLeadDistricts()
    salesOptions.value = await fetchSalesOptions()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

async function refresh() {
  await Promise.all([loadLeads(), loadOptions()])
}

function search() {
  page.value = 1
  loadLeads()
}

function onSelectionChange(value: LeadView[]) {
  selected.value = value
}

function formatTime(value?: string) {
  return value ? new Date(value).toLocaleString('zh-CN', { hour12: false }) : '-'
}

const assignVisible = ref(false)
const assignMode = ref<'single' | 'batch'>('single')
const assignTarget = ref<LeadView | null>(null)
const assignSalesId = ref<number>()
const assigning = ref(false)

function openAssign(row: LeadView) {
  assignMode.value = 'single'
  assignTarget.value = row
  assignSalesId.value = undefined
  assignVisible.value = true
}

function openBatchAssign() {
  if (selected.value.length === 0) {
    ElMessage.warning('请先勾选要分配的线索')
    return
  }
  assignMode.value = 'batch'
  assignTarget.value = null
  assignSalesId.value = undefined
  assignVisible.value = true
}

async function submitAssign() {
  if (!assignSalesId.value) {
    ElMessage.warning('请选择业务员')
    return
  }
  assigning.value = true
  try {
    if (assignMode.value === 'single' && assignTarget.value) {
      await assignLead(assignTarget.value.id, assignSalesId.value)
      ElMessage.success('线索已分配')
    } else {
      const count = await batchAssignLeads(selected.value.map((item) => item.id), assignSalesId.value)
      ElMessage.success(`已分配 ${count} 条线索`)
    }
    assignVisible.value = false
    await refresh()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    assigning.value = false
  }
}

const importVisible = ref(false)
const importFile = ref<File | null>(null)
const preview = ref<ImportPreview | null>(null)
const previewing = ref(false)
const importing = ref(false)

function openImport() {
  importFile.value = null
  preview.value = null
  importVisible.value = true
}

function onFileChange(file: UploadFile) {
  importFile.value = file.raw ?? null
  preview.value = null
}

async function startPreview() {
  if (!importFile.value) {
    ElMessage.warning('请先选择文件')
    return
  }
  previewing.value = true
  try {
    preview.value = await previewLeadImport(importFile.value)
    if (preview.value.importable === 0) {
      ElMessage.warning('没有可导入的数据，请检查文件内容')
    }
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    previewing.value = false
  }
}

async function confirmImport() {
  if (!preview.value) return
  importing.value = true
  try {
    const count = await confirmLeadImport(preview.value.batchId)
    ElMessage.success(`成功导入 ${count} 条线索`)
    importVisible.value = false
    await refresh()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    importing.value = false
  }
}

async function downloadTemplate() {
  try {
    const blob = await downloadLeadTemplate()
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = '线索导入模板.xlsx'
    link.click()
    URL.revokeObjectURL(url)
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

async function copyText(text?: string) {
  if (!text) return
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success('已复制信用代码')
  } catch {
    ElMessage.warning('复制失败，请手动选择复制')
  }
}

onMounted(refresh)
</script>

<template>
  <div class="leads-page">
    <div class="notice-bar">
      <strong>公海线索</strong>
      <span>工商登记线索导入后进入公海，按统一社会信用代码自动去重；分配给业务员后即时同步为其客户。</span>
    </div>

    <section class="card leads-card">
      <div class="card-head">
        <div>
          <h3>公海线索（{{ total }}）</h3>
          <p class="hint">共 {{ total }} 条待分配线索，勾选后可批量分配</p>
        </div>
        <div class="head-actions">
          <button class="btn ghost" type="button" @click="openImport">📥 导入线索</button>
          <button class="btn" type="button" @click="openBatchAssign">☰ 批量分配</button>
        </div>
      </div>

      <div class="search">
        <input v-model="keyword" placeholder="🔍 搜索门店 / 地址 / 信用代码" @keyup.enter="search" />
        <select v-model="district" @change="search">
          <option value="">全部区县</option>
          <option v-for="item in districts" :key="item" :value="item">{{ item }}</option>
        </select>
        <button class="btn" type="button" @click="search">查询</button>
        <span v-if="selected.length" class="selected-hint">已选 {{ selected.length }} 条</span>
      </div>

      <el-table v-loading="loading" :data="rows" class="lead-table" @selection-change="onSelectionChange">
        <el-table-column type="selection" width="44" />
        <el-table-column label="门店" min-width="190">
          <template #default="{ row }">
            <div class="cell-stack">
              <strong>{{ row.name }}</strong>
              <span class="sub">{{ formatTime(row.createdAt) }} 导入</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="信用代码" width="180">
          <template #default="{ row }">
            <span v-if="row.creditCode" class="credit" @click="copyText(row.creditCode)">{{ row.creditCode }}</span>
            <span v-else class="sub">—</span>
          </template>
        </el-table-column>
        <el-table-column label="联系人" width="120">
          <template #default="{ row }">
            <div class="cell-stack">
              <span>{{ row.contact || '未填写' }}</span>
              <span class="sub">{{ row.phone || '无电话' }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="地址" min-width="240">
          <template #default="{ row }">
            <div class="cell-stack">
              <span>{{ [row.province, row.city, row.district].filter(Boolean).join(' ') || '—' }}</span>
              <span class="sub">{{ row.address || row.rawAddress || '—' }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="来源" width="100">
          <template #default>
            <span class="tag blue">工商导入</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <span class="tag orange">{{ row.status === 'PENDING' ? '待分配' : row.status }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="90" fixed="right">
          <template #default="{ row }">
            <button class="btn mini" type="button" @click="openAssign(row)">分配</button>
          </template>
        </el-table-column>
        <template #empty>
          <div class="empty">公海暂无待分配线索</div>
        </template>
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="size"
          layout="total, prev, pager, next"
          :total="total"
          @current-change="loadLeads"
        />
      </div>
    </section>

    <el-dialog
      v-model="assignVisible"
      :title="assignMode === 'single' ? '分配线索' : '批量分配线索'"
      width="440px"
      class="proto-dialog"
    >
      <div v-if="assignTarget" class="assign-target">
        <strong>{{ assignTarget.name }}</strong>
        <span class="sub">
          {{ [assignTarget.province, assignTarget.city, assignTarget.district].filter(Boolean).join(' ') }}
          {{ assignTarget.address || assignTarget.rawAddress || '' }}
        </span>
      </div>
      <div v-else class="assign-target">
        <strong>已选 {{ selected.length }} 条线索</strong>
        <span class="sub">{{ selected.map((item) => item.name).join('、') }}</span>
      </div>

      <div class="fi">
        <label>选择业务员</label>
        <el-select v-model="assignSalesId" placeholder="请选择在职业务员" class="full">
          <el-option
            v-for="option in salesOptions"
            :key="option.id"
            :label="`${option.name}（${option.phone}）`"
            :value="option.id"
          />
        </el-select>
      </div>
      <p v-if="salesOptions.length === 0" class="form-hint">暂无在职业务员，请先在账号资料中审核通过业务员账号。</p>

      <div class="actions">
        <button class="btn ghost" type="button" @click="assignVisible = false">取消</button>
        <button class="btn" type="button" :disabled="assigning" @click="submitAssign">
          {{ assigning ? '分配中…' : '确认分配' }}
        </button>
      </div>
    </el-dialog>

    <el-dialog v-model="importVisible" title="导入线索到公海" width="820px" top="5vh" class="proto-dialog import-dialog">
      <div class="import-head">
        <p class="import-tip">
          支持 .xlsx、.xls、.csv；表头需包含“字号名称”“经营场所”，可选“统一社会信用代码”“经营者姓名”。
          按统一社会信用代码去重，地址自动拆分省 / 市 / 区县。
        </p>
        <button class="btn ghost mini" type="button" @click="downloadTemplate">⬇ 下载模板</button>
      </div>

      <div class="steps">
        <div class="step" :class="{ on: !importFile, done: !!importFile }">
          <span class="idx">1</span><span>选择文件</span>
        </div>
        <div class="step" :class="{ on: !!importFile && !preview, done: !!preview }">
          <span class="idx">2</span><span>解析预览</span>
        </div>
        <div class="step" :class="{ on: !!preview }">
          <span class="idx">3</span><span>确认导入</span>
        </div>
      </div>

      <el-upload
        drag
        :auto-upload="false"
        :limit="1"
        accept=".xlsx,.xls,.csv"
        :on-change="onFileChange"
        class="uploader"
      >
        <el-icon class="upload-icon"><UploadFilled /></el-icon>
        <div class="el-upload__text">拖拽文件到此处，或<em>点击选择</em></div>
        <template #tip>
          <div class="el-upload__tip">单次建议 5000 条以内，重复与无效数据将在预览中标注。</div>
        </template>
      </el-upload>

      <div class="import-actions">
        <button class="btn ghost" type="button" :disabled="!importFile || previewing" @click="startPreview">
          {{ previewing ? '解析中…' : preview ? '重新解析' : '解析预览' }}
        </button>
        <button
          class="btn"
          type="button"
          :disabled="!preview || preview.importable === 0 || importing"
          @click="confirmImport"
        >
          {{ importing ? '导入中…' : '确认导入' }}<template v-if="preview && preview.importable">（{{ preview.importable }} 条）</template>
        </button>
      </div>

      <template v-if="preview">
        <div class="stats">
          <div class="stat">
            <span class="n">{{ preview.total }}</span>
            <span class="l">总行数</span>
          </div>
          <div class="stat ok">
            <span class="n">{{ preview.importable }}</span>
            <span class="l">可导入</span>
          </div>
          <div class="stat warn">
            <span class="n">{{ preview.duplicates }}</span>
            <span class="l">重复跳过</span>
          </div>
          <div class="stat danger">
            <span class="n">{{ preview.invalid }}</span>
            <span class="l">无效跳过</span>
          </div>
        </div>

        <div v-if="Object.keys(preview.districtCounts).length" class="district-tags">
          <span class="label">区域分布：</span>
          <span v-for="(count, name) in preview.districtCounts" :key="name" class="tag blue">{{ name }} {{ count }}</span>
        </div>

        <div v-if="preview.invalidSamples.length" class="alert-block danger">
          <strong>部分数据无效，已自动跳过（{{ preview.invalid }} 条）</strong>
          <p v-for="item in preview.invalidSamples" :key="item.rowNumber">
            第 {{ item.rowNumber }} 行：{{ item.name || '未命名' }} - {{ item.reason }}
          </p>
        </div>

        <div v-if="preview.duplicateSamples.length" class="alert-block warn">
          <strong>重复线索已自动跳过（{{ preview.duplicates }} 条）</strong>
          <p v-for="item in preview.duplicateSamples" :key="`${item.creditCode}-${item.name}`">
            {{ item.name }} · {{ item.creditCode || '无信用代码' }} - {{ item.reason }}
          </p>
        </div>

        <el-table :data="preview.samples" size="small" class="sample-table">
          <el-table-column prop="name" label="字号名称" min-width="180" />
          <el-table-column prop="district" label="区域" width="90" />
          <el-table-column label="地址" min-width="220">
            <template #default="{ row }">{{ row.address || row.rawAddress }}</template>
          </el-table-column>
          <el-table-column prop="contact" label="经营者" width="100" />
        </el-table>
        <p class="sample-hint">仅展示前 {{ preview.samples.length }} 条预览数据</p>
      </template>

      <div class="actions">
        <button class="btn ghost" type="button" @click="importVisible = false">取消</button>
      </div>
    </el-dialog>
  </div>
</template>

<style scoped>
.leads-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.notice-bar {
  margin-bottom: 0;
  display: flex;
  align-items: baseline;
  gap: 8px;
}

.notice-bar strong {
  font-size: 13px;
}

.card {
  margin-bottom: 0;
}

.card-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 6px;
}

.card-head h3 {
  margin: 0;
  font-size: 16px;
}

.card-head .hint {
  margin: 4px 0 0;
}

.head-actions {
  display: flex;
  gap: 8px;
  flex-shrink: 0;
}

.search input {
  background: #fff;
  color: var(--ink);
}

.search select {
  padding: 9px 12px;
  border: 1px solid var(--line);
  border-radius: 10px;
  font-size: 13px;
  font-family: inherit;
  background: #fff;
  color: var(--ink);
  cursor: pointer;
}

.search select:focus {
  outline: none;
  border-color: var(--brand);
}

.selected-hint {
  margin-left: auto;
  font-size: 12px;
  color: var(--brand);
  font-weight: 600;
  white-space: nowrap;
}

.lead-table {
  --el-table-border-color: var(--line);
  --el-table-header-bg-color: #fff;
  --el-table-header-text-color: var(--ink3);
  --el-table-row-hover-bg-color: #f7f6f4;
  --el-table-text-color: var(--ink);
  font-size: 13px;
}

.lead-table :deep(th.el-table__cell) {
  padding: 9px 10px;
  font-size: 11px;
  font-weight: 600;
  color: var(--ink3);
}

.lead-table :deep(td.el-table__cell) {
  padding: 12px 10px;
}

.cell-stack {
  display: flex;
  flex-direction: column;
  gap: 3px;
  line-height: 1.45;
}

.cell-stack strong {
  font-size: 13px;
  color: var(--ink);
}

.sub {
  font-size: 11px;
  color: var(--ink3);
  line-height: 1.5;
}

.credit {
  font-size: 12px;
  color: var(--ink3);
  cursor: pointer;
  word-break: break-all;
}

.credit:hover {
  color: var(--brand);
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.assign-target {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 10px 12px;
  margin-bottom: 14px;
  background: #fbf7f3;
  border: 1px solid var(--line);
  border-radius: 10px;
  font-size: 13px;
}

.form-hint {
  margin: 8px 0 0;
  font-size: 12px;
  color: var(--warn);
}

.full {
  width: 100%;
}

.actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 18px;
}

.import-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
}

.import-tip {
  margin: 0;
  font-size: 12px;
  line-height: 1.7;
  color: var(--ink3);
}

.steps {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 16px 0;
}

.step {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 8px 10px;
  border: 1px solid var(--line);
  border-radius: 10px;
  font-size: 12px;
  color: var(--ink3);
  background: #fff;
}

.step .idx {
  width: 18px;
  height: 18px;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: #f1efec;
  color: var(--ink3);
  font-size: 11px;
  font-weight: 700;
}

.step.on {
  border-color: var(--brand);
  color: var(--brand);
  background: var(--brand-soft);
  font-weight: 600;
}

.step.on .idx {
  background: var(--brand);
  color: #fff;
}

.step.done {
  border-color: #fbd0b5;
  color: var(--ink2);
  background: #fffaf6;
}

.step.done .idx {
  background: #fdd9c0;
  color: #a8480e;
}

.uploader {
  width: 100%;
}

.uploader :deep(.el-upload) {
  width: 100%;
}

.uploader :deep(.el-upload-dragger) {
  width: 100%;
  padding: 22px;
  border: 2px dashed var(--line);
  border-radius: 12px;
  background: #fbfaf8;
}

.uploader :deep(.el-upload-dragger:hover) {
  border-color: var(--brand);
  background: var(--brand-soft);
}

.upload-icon {
  font-size: 30px;
  color: var(--ink3);
  margin-bottom: 6px;
}

.uploader :deep(.el-upload__text) {
  font-size: 13px;
  font-weight: 600;
  color: var(--ink2);
}

.uploader :deep(.el-upload__text em) {
  color: var(--brand);
  font-style: normal;
}

.uploader :deep(.el-upload__tip) {
  margin-top: 8px;
  font-size: 11px;
  color: var(--ink3);
}

.import-actions {
  justify-content: flex-start;
  margin: 16px 0 4px;
}

.stats {
  grid-template-columns: repeat(4, minmax(0, 1fr));
  margin: 16px 0 14px;
}

.stats .stat {
  padding: 14px 16px;
  background: #fbfaf8;
  box-shadow: none;
  border: 1px solid var(--line);
}

.stats .stat .n {
  display: block;
  font-size: 24px;
  font-weight: 800;
  color: var(--ink);
}

.stats .stat .l {
  display: block;
  margin-top: 2px;
}

.stats .stat.ok .n {
  color: var(--ok);
}

.stats .stat.warn .n {
  color: var(--warn);
}

.stats .stat.danger .n {
  color: var(--danger);
}

.district-tags {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  margin-bottom: 12px;
}

.district-tags .label {
  font-size: 12px;
  color: var(--ink3);
}

.alert-block {
  margin-bottom: 12px;
  padding: 10px 14px;
  border-radius: 10px;
  border: 1px solid;
  font-size: 12px;
}

.alert-block.danger {
  background: #fef2f2;
  border-color: #fecaca;
  color: #991b1b;
}

.alert-block.warn {
  background: #fffbeb;
  border-color: #fde68a;
  color: #92400e;
}

.alert-block strong {
  display: block;
  margin-bottom: 4px;
  font-size: 12px;
}

.alert-block p {
  margin: 2px 0;
  line-height: 1.6;
}

.sample-table {
  margin-top: 6px;
  --el-table-header-bg-color: #fbfaf8;
}

.sample-hint {
  margin: 8px 0 0;
  font-size: 11px;
  color: var(--ink3);
  text-align: right;
}

@media (max-width: 720px) {
  .card-head {
    flex-direction: column;
    align-items: stretch;
  }

  .head-actions {
    justify-content: flex-end;
  }

  .steps {
    flex-direction: column;
  }

  .stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
