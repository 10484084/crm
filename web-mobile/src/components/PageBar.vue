<script setup lang="ts">
import { useRouter } from 'vue-router'

defineProps<{
  title: string
  sub?: string
  back?: boolean
}>()

const router = useRouter()

function goBack() {
  if (window.history.length > 1) {
    router.back()
  } else {
    router.replace('/workbench')
  }
}
</script>

<template>
  <header class="appbar">
    <button v-if="back" class="back" type="button" aria-label="返回" @click="goBack">‹</button>
    <div class="title">
      {{ title }}
      <div v-if="sub" class="sub">{{ sub }}</div>
    </div>
    <slot />
  </header>
</template>
