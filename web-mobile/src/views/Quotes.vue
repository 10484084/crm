<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showToast } from 'vant'
import { fetchQuotes } from '@/api/quote'
import { errorMessage } from '@/api/http'
import QuotePreview from '@/components/QuotePreview.vue'
import PageBar from '@/components/PageBar.vue'
import { useAuthStore } from '@/stores/auth'
import type { QuoteView } from '@/types/api'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const keyword = ref('')
const rows = ref<QuoteView[]>([])
const total = ref(0)
const page = ref(1)
const loading = ref(false)
const finished = ref(false)
const loadedOnce = ref(false)
const previewId = ref<number>()
const previewVisible = ref(false)

async function load(reset = false) {
  if (loading.value) return
  loading.value = true
  try {
    const result = await fetchQuotes({ keyword: keyword.value.trim() || undefined, page: page.value, size: 20 })
    rows.value = reset ? result.list : [...rows.value, ...result.list]
    total.value = result.total
    finished.value = rows.value.length >= result.total
    page.value += 1
    loadedOnce.value = true
  } catch (error) {
    showToast(errorMessage(error))
    finished.value = true
  } finally {
    loading.value = false
  }
}

function reload() {
  page.value = 1
  rows.value = []
  finished.value = false
  loadedOnce.value = false
  load(true)
}

let timer: ReturnType<typeof setTimeout> | undefined
watch(keyword, () => {
  if (timer) clearTimeout(timer)
  timer = setTimeout(reload, 300)
})

function view(row: QuoteView) {
  previewId.value = row.id
  previewVisible.value = true
}

function money(value: number) {
  return `¥${Number(value || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2 })}`
}

onMounted(() => {
  reload()
  if (route.query.view) {
    previewId.value = Number(route.query.view)
    previewVisible.value = true
  }
})

onBeforeUnmount(() => {
  if (timer) clearTimeout(timer)
})
</script>

<template>
  <PageBar title="报价管理" back />
  <div class="screen quotes-page">
    <div class="search">
      <van-icon name="search" size="15" />
      <input v-model="keyword" placeholder="搜索报价单号 / 客户" />
    </div>

    <van-list v-model:loading="loading" :finished="finished" finished-text="没有更多了" :immediate-check="false" @load="load(false)">
      <div v-if="rows.length" class="card quote-card">
        <div v-for="row in rows" :key="row.id" class="row" @click="view(row)">
          <div class="ic"><van-icon name="bill-o" size="18" /></div>
          <div class="body">
            <div class="t">
              {{ row.customerName }}<span v-if="auth.isAdmin" class="owner"> · {{ row.ownerName }}</span>
            </div>
            <div class="d">{{ row.quoteNo }} · {{ row.itemCount }} 项商品</div>
          </div>
          <div class="right">
            <span class="tag" :class="row.status === 'DRAFT' ? 'gray' : 'green'">{{ row.status === 'DRAFT' ? '草稿' : '已发送' }}</span>
            <div class="amt">{{ money(row.totalAmount) }}</div>
            <button class="edit-link" type="button" @click.stop="router.push(`/quotes/${row.id}/edit`)">编辑</button>
          </div>
        </div>
      </div>
    </van-list>

    <div v-if="loadedOnce && !loading && rows.length === 0" class="card empty">
      还没有报价单，点击右下角 “+” 新建报价
    </div>

    <button class="fab" type="button" aria-label="新建报价" @click="router.push('/quotes/new')">+</button>

    <QuotePreview v-model:show="previewVisible" :quote-id="previewId" />
  </div>
</template>

<style scoped>
.quotes-page { padding-bottom: 96px; }
.search { margin-bottom: 12px; }
.search input::placeholder { color: var(--ink3); }
.quote-card { padding: 2px 14px; }
.quote-card .row { cursor: pointer; }
.quote-card .row:last-child { border-bottom: none; }
.owner { color: var(--ink3); font-weight: 400; }
.quote-card .right { display: flex; flex-direction: column; align-items: flex-end; gap: 4px; }
.edit-link { border: 0; background: transparent; color: var(--brand); font-size: 11px; padding: 0; line-height: 1; }
</style>
