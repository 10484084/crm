<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { showConfirmDialog, showToast } from 'vant'
import { claimLead, fetchLeads } from '@/api/business'
import { errorMessage } from '@/api/http'
import type { LeadView } from '@/types/api'
import PageBar from '@/components/PageBar.vue'

const router = useRouter()
const keyword = ref('')
const list = ref<LeadView[]>([])
const total = ref(0)
const page = ref(1)
const size = 20
const loading = ref(false)
const finished = ref(false)
const loadedOnce = ref(false)
const claimingId = ref<number | null>(null)

async function loadPage(reset = false) {
  if (loading.value) return
  loading.value = true
  try {
    const result = await fetchLeads({
      keyword: keyword.value.trim() || undefined,
      page: page.value,
      size
    })
    total.value = result.total
    if (reset) {
      list.value = result.list
    } else {
      list.value = [...list.value, ...result.list]
    }
    finished.value = list.value.length >= result.total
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
  list.value = []
  finished.value = false
  loadedOnce.value = false
  loadPage(true)
}

let timer: ReturnType<typeof setTimeout> | undefined
watch(keyword, () => {
  if (timer) clearTimeout(timer)
  timer = setTimeout(reload, 300)
})

async function handleClaim(lead: LeadView) {
  try {
    await showConfirmDialog({
      title: '认领线索',
      message: `确认认领「${lead.name}」？认领后将自动生成归属你的客户。`,
      confirmButtonText: '确认认领'
    })
  } catch {
    return
  }
  claimingId.value = lead.id
  try {
    const customerId = await claimLead(lead.id)
    showToast('认领成功，已生成客户')
    await router.push(`/customers/${customerId}`)
  } catch (error) {
    showToast(errorMessage(error))
    reload()
  } finally {
    claimingId.value = null
  }
}

onMounted(() => {
  reload()
})

onBeforeUnmount(() => {
  if (timer) clearTimeout(timer)
})
</script>

<template>
  <PageBar title="公海线索" back />
  <div class="screen leads-page">
    <div class="card leads-sum">
      <p>公海线索 <b>{{ total }}</b> 条待认领 · 认领后长期归属，自动转客户跟踪</p>
    </div>

    <label class="search">
      <van-icon name="search" />
      <input v-model="keyword" type="search" enterkeyhint="search" placeholder="搜索门店、地址、信用代码" />
    </label>

    <div class="card leads-card">
      <van-list
        v-model:loading="loading"
        :finished="finished"
        :finished-text="list.length ? '没有更多了' : ''"
        :immediate-check="false"
        @load="loadPage(false)"
      >
        <div v-for="lead in list" :key="lead.id" class="row lead-row">
          <div class="ic">
            <van-icon name="shop-o" size="18" />
          </div>
          <div class="body">
            <div class="t">{{ lead.name }}</div>
            <div class="d addr">{{ lead.address || lead.rawAddress || '未填写地址' }}</div>
            <div class="d">
              {{ lead.contact || '未填写联系人' }}
              <template v-if="lead.phone"> · {{ lead.phone }}</template>
              · {{ lead.district || '其他' }}
            </div>
            <div v-if="lead.creditCode" class="d credit">信用代码：{{ lead.creditCode }}</div>
          </div>
          <div class="right">
            <span class="tag orange">{{ lead.rawAddress ? '工商导入' : '系统线索' }}</span>
            <button
              class="btn mini"
              type="button"
              :disabled="claimingId === lead.id"
              @click="handleClaim(lead)"
            >
              {{ claimingId === lead.id ? '认领中…' : '认领' }}
            </button>
          </div>
        </div>
      </van-list>

      <div v-if="loadedOnce && !loading && list.length === 0" class="empty">
        公海暂无可认领线索，换个关键词试试
      </div>
    </div>
  </div>
</template>

<style scoped>
.leads-page {
  padding-bottom: 24px;
}

.leads-sum {
  background: linear-gradient(135deg, #fff6ef, #fff2ea);
  padding: 12px 14px;
  margin-bottom: 12px;
}

.leads-sum p {
  margin: 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--ink2);
}

.leads-sum b {
  color: var(--brand);
  font-size: 16px;
  margin: 0 2px;
}

.search .van-icon {
  font-size: 15px;
  color: var(--ink3);
}

.search input {
  font-size: 13px;
}

.leads-card {
  padding: 0 14px;
}

.lead-row {
  align-items: flex-start;
  padding: 13px 0;
}

.lead-row .body {
  padding-top: 1px;
}

.lead-row .t {
  white-space: normal;
  line-height: 1.4;
}

.lead-row .addr {
  white-space: normal;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  line-height: 1.45;
}

.lead-row .credit {
  font-size: 10px;
}

.lead-row .right {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 8px;
  max-width: 92px;
}

.lead-row .right .tag {
  white-space: nowrap;
}

.lead-row .btn.mini:disabled {
  opacity: 0.6;
}
</style>
