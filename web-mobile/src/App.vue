<script setup lang="ts">
import { onMounted } from 'vue'
import RealnameDialog from '@/components/RealnameDialog.vue'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()

onMounted(() => {
  auth.bootstrap()
})
</script>

<template>
  <div class="app-shell">
    <router-view />
    <RealnameDialog />
  </div>
</template>
