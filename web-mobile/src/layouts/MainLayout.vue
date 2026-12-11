<script setup lang="ts">
import { useRoute } from 'vue-router'

const route = useRoute()

const tabs = [
  { path: '/workbench', label: '工作台', icon: 'wap-home-o' },
  { path: '/customers', label: '客户', icon: 'friends-o' },
  { path: '/todos', label: '待办', icon: 'todo-list-o' },
  { path: '/profile', label: '我的', icon: 'user-o' }
]
</script>

<template>
  <div class="main-layout">
    <router-view />
    <nav class="tabbar">
      <router-link
        v-for="tab in tabs"
        :key="tab.path"
        :to="tab.path"
        class="tab"
        :class="{ on: route.path === tab.path }"
      >
        <span class="ic"><van-icon :name="tab.icon" size="20" /></span>
        <span>{{ tab.label }}</span>
      </router-link>
    </nav>
  </div>
</template>

<style scoped>
.main-layout {
  min-height: 100vh;
  padding-bottom: 72px;
}
</style>
