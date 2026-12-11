<script setup lang="ts">
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ApiError, errorMessage } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import logo from '@/assets/logo.png'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()

const form = ref({ phone: '', password: '' })
const loading = ref(false)
const blockedMessage = ref('')

async function handleLogin() {
  if (!form.value.phone.trim() || !form.value.password) {
    ElMessage.warning('请输入账号和密码')
    return
  }
  loading.value = true
  blockedMessage.value = ''
  try {
    await auth.login(form.value.phone.trim(), form.value.password)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
    await router.replace(redirect.startsWith('/') ? redirect : '/dashboard')
  } catch (error) {
    if (error instanceof ApiError && (error.code === 403 || error.code === 401)) {
      blockedMessage.value = error.message
      return
    }
    ElMessage.error(errorMessage(error))
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <div class="login-card">
      <div class="brand">
        <img :src="logo" alt="安付 CRM" />
      </div>
      <h2>管理员登录</h2>
      <p class="sub">请使用管理员账号进入管理后台</p>

      <div v-if="blockedMessage" class="notice-bar">{{ blockedMessage }}</div>

      <div class="fi">
        <label>账号</label>
        <input v-model="form.phone" placeholder="请输入管理员账号" autocomplete="username" @keyup.enter="handleLogin" />
      </div>
      <div class="fi">
        <label>密码</label>
        <input
          v-model="form.password"
          type="password"
          placeholder="请输入密码"
          autocomplete="current-password"
          @keyup.enter="handleLogin"
        />
      </div>

      <button class="btn submit" type="button" :disabled="loading" @click="handleLogin">
        {{ loading ? '登录中…' : '登 录' }}
      </button>
    </div>
  </div>
</template>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
  background: linear-gradient(135deg, #fff7f0, #f5f5f4 55%, #fff);
}

.login-card {
  width: 380px;
  max-width: 100%;
  background: #fff;
  border-radius: 20px;
  padding: 32px;
  box-shadow: 0 20px 60px rgba(43, 33, 24, 0.12);
  border: 1px solid #f0e8e1;
}

.brand {
  text-align: center;
  margin-bottom: 18px;
}

.brand img {
  height: 30px;
  max-width: 100%;
  display: inline-block;
}

.login-card h2 {
  margin: 0;
  font-size: 20px;
  text-align: center;
}

.sub {
  margin: 6px 0 22px;
  font-size: 12px;
  color: var(--ink3);
  text-align: center;
}

.submit {
  width: 100%;
  margin-top: 8px;
  padding: 11px;
  letter-spacing: 4px;
}
</style>
