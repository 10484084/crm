<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()
const title = computed(() => String(route.params.title || '功能'))
</script>

<template>
  <div class="placeholder-page">
    <van-nav-bar :title="title" left-arrow @click-left="router.back()" />
    <van-empty image="search" :description="`${title}模块正在建设中`" />
    <div class="actions">
      <van-button type="primary" round @click="router.replace('/workbench')">返回工作台</van-button>
    </div>
  </div>
</template>

<style scoped>
.placeholder-page {
  min-height: 100vh;
  background: var(--bg);
}

.actions {
  display: flex;
  justify-content: center;
}
</style>
