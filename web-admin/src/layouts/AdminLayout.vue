<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import {
  DataAnalysis,
  Document,
  Goods,
  Setting,
  Share,
  User,
  UserFilled
} from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import logo from '@/assets/logo.png'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const menus = [
  { path: '/dashboard', title: '数据看板', icon: DataAnalysis },
  { path: '/leads', title: '公海线索', icon: Share },
  { path: '/customers', title: '全局客户', icon: User },
  { path: '/products', title: '商品管理', icon: Goods },
  { path: '/accounts', title: '账号资料', icon: UserFilled },
  { path: '/logs', title: '操作日志', icon: Document },
  { path: '/settings', title: '系统设置', icon: Setting }
]

const currentTitle = computed(() => {
  const matched = menus.find((item) => route.path === item.path)
  return matched?.title ?? '数据看板'
})

const initial = computed(() => auth.user?.name?.slice(0, 1) || '安')

async function handleCommand(command: string) {
  if (command !== 'logout') return
  await ElMessageBox.confirm('确定退出当前管理员账号？', '退出登录', {
    confirmButtonText: '退出',
    cancelButtonText: '取消',
    type: 'warning'
  })
  await auth.logout()
  await router.replace('/login')
}
</script>

<template>
  <div class="layout">
    <header class="topbar">
      <div class="brand">
        <img :src="logo" alt="安付 CRM" />
      </div>
      <div class="tb-right">
        <h1>{{ currentTitle }}</h1>
        <div class="who">
          <span class="ava">{{ initial }}</span>
          <span>{{ auth.user?.name }}</span>
          <button class="btn ghost mini" type="button" @click="handleCommand('logout')">退出登录</button>
        </div>
      </div>
    </header>

    <aside class="side">
      <div class="logo">
        <div class="t">安付 CRM</div>
        <div class="d">管理后台</div>
      </div>
      <nav>
        <button
          v-for="item in menus"
          :key="item.path"
          class="nav-item"
          :class="{ on: route.path === item.path }"
          type="button"
          @click="router.push(item.path)"
        >
          <el-icon><component :is="item.icon" /></el-icon>
          <span>{{ item.title }}</span>
        </button>
      </nav>
      <div class="foot">V1.0.0 · 正式环境</div>
    </aside>

    <main class="main">
      <router-view />
    </main>
  </div>
</template>
