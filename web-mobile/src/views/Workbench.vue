<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { fetchDashboardSummary } from '@/api/auth'
import { useAuthStore } from '@/stores/auth'
import type { DashboardSummary } from '@/types/api'
import PageBar from '@/components/PageBar.vue'

const router = useRouter()
const auth = useAuthStore()
const summary = ref<DashboardSummary>({ todayTodo: 0, tomorrowTodo: 0, signedCustomers: 0 })

const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 6) return '夜深了'
  if (hour < 12) return '早上好'
  if (hour < 18) return '下午好'
  return '晚上好'
})

const quickEntries = [
  { title: '新增客户', icon: 'add-o', path: '/customers?create=1' },
  { title: '公海线索', icon: 'friends-o', path: '/leads' },
  { title: '新建报价', icon: 'bill-o', path: '/quotes/new' },
  { title: '生成合同', icon: 'description', path: '/contracts/new' }
]

async function loadSummary() {
  try {
    summary.value = await fetchDashboardSummary()
  } catch {
    // 工作台统计失败时保持 0，不阻塞页面
  }
}

function openTodos(filter: 'today' | 'tomorrow') {
  router.push({ path: '/todos', query: { filter } })
}

onMounted(loadSummary)
</script>

<template>
  <PageBar title="工作台" />
  <div class="screen">
    <div class="hero">
      <div class="hi">{{ greeting }}，{{ auth.user?.name }} 👋</div>
      <div class="nm">今天有 {{ summary.todayTodo }} 件事要做</div>
      <div class="stats">
        <button class="stat" type="button" @click="openTodos('today')">
          <div class="n">{{ summary.todayTodo }}</div>
          <div class="l">今日待办事项</div>
        </button>
        <button class="stat" type="button" @click="openTodos('tomorrow')">
          <div class="n">{{ summary.tomorrowTodo }}</div>
          <div class="l">明日待办事项</div>
        </button>
        <button
          class="stat"
          type="button"
          @click="router.push({ path: '/customers', query: { status: 'SIGNED' } })"
        >
          <div class="n">{{ summary.signedCustomers }}</div>
          <div class="l">已签约客户</div>
        </button>
      </div>
    </div>

    <div class="card">
      <div class="sec-title">快捷入口</div>
      <div class="grid">
        <button
          v-for="item in quickEntries"
          :key="item.title"
          class="gitem"
          type="button"
          @click="router.push(item.path)"
        >
          <div class="ic"><van-icon :name="item.icon" size="20" /></div>
          <div class="tx">{{ item.title }}</div>
        </button>
      </div>
    </div>
  </div>
</template>
