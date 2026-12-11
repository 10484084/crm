<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const title = computed(() => String(route.meta.title || '功能模块'))
</script>

<template>
  <div class="placeholder">
    <div class="toolbar">
      <div>
        <h2 class="page-title">{{ title }}</h2>
        <p class="page-sub">该模块已纳入本期建设计划，将在后续阶段接入真实数据。</p>
      </div>
    </div>
    <div class="page-card body">
      <el-empty :description="`${title}正在建设中`" :image-size="120" />
    </div>
  </div>
</template>

<style scoped>
.placeholder {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.body {
  min-height: 420px;
  display: flex;
  align-items: center;
  justify-content: center;
}
</style>
