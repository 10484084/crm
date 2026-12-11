<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showToast } from 'vant'
import { ApiError, errorMessage } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { isWeCom, weComAuthorizeUrl } from '@/utils/wecom'
import logo from '@/assets/logo.png'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()

const inWeCom = isWeCom()
const wecomError = computed(() =>
  typeof route.query.wecom_error === 'string' ? route.query.wecom_error : ''
)
const phone = ref('')
const password = ref('')
const loading = ref(false)
const showBlocked = ref(false)
const blockedMessage = ref('')

function handleWeComLogin() {
  window.location.assign(weComAuthorizeUrl('/workbench'))
}

async function handleLogin() {
  if (!phone.value.trim() || !password.value) {
    showToast('请输入账号和密码')
    return
  }
  loading.value = true
  try {
    await auth.login(phone.value.trim(), password.value)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
    await router.replace(redirect.startsWith('/') ? redirect : '/workbench')
  } catch (error) {
    if (error instanceof ApiError && error.code === 403) {
      blockedMessage.value = error.message
      showBlocked.value = true
      return
    }
    showToast(errorMessage(error))
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login">
    <div class="brand">
      <img :src="logo" alt="安付" />
    </div>
    <h2>安付工作台</h2>

    <div v-if="wecomError" class="wecom-error">{{ wecomError }}</div>

    <template v-if="inWeCom">
      <button class="btn wecom-btn" type="button" @click="handleWeComLogin">企业微信一键登录</button>
      <div class="divider"><span>或使用账号密码登录</span></div>
    </template>

    <div class="fi">
      <label>手机号</label>
      <input
        v-model="phone"
        placeholder="请输入注册手机号"
        maxlength="32"
        autocomplete="username"
        @keyup.enter="handleLogin"
      />
    </div>
    <div class="fi">
      <label>密码</label>
      <input
        v-model="password"
        type="password"
        placeholder="请输入密码"
        autocomplete="current-password"
        @keyup.enter="handleLogin"
      />
    </div>

    <button class="btn" type="button" :disabled="loading" @click="handleLogin">
      {{ loading ? '登录中…' : '登 录' }}
    </button>

    <div class="lg-tip">
      <template v-if="inWeCom">企业微信成员可直接一键登录，无需注册。</template>
      <template v-else>还没有账号？<a @click="router.push('/register')">注册新账号</a>（需管理员审核）</template>
    </div>

    <van-dialog v-model:show="showBlocked" title="无法登录" confirm-button-text="返回登录">
      <div class="blocked-content">{{ blockedMessage }}</div>
    </van-dialog>
  </div>
</template>

<style scoped>
.brand {
  margin: 0 auto 20px;
}

.brand img {
  width: 180px;
  max-width: 70vw;
  display: block;
  margin: 0 auto;
}

.login h2 {
  margin-bottom: 24px;
}

.blocked-content {
  padding: 20px 16px;
  font-size: 13px;
  line-height: 1.7;
  color: var(--ink2);
}

.wecom-error {
  margin: 0 0 14px;
  padding: 10px 12px;
  border-radius: 10px;
  background: #fdecec;
  color: #b42318;
  font-size: 12px;
  line-height: 1.6;
}

.wecom-btn {
  margin-bottom: 14px;
}

.divider {
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 4px 0 16px;
  color: var(--ink3);
  font-size: 12px;
}

.divider::before,
.divider::after {
  content: '';
  flex: 1;
  height: 1px;
  background: var(--line);
}

</style>
