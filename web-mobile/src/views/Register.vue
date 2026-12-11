<script setup lang="ts">
import { computed, onBeforeUnmount, ref } from 'vue'
import { useRouter } from 'vue-router'
import { showDialog, showToast } from 'vant'
import { register, sendSmsCode } from '@/api/auth'
import { errorMessage } from '@/api/http'

const router = useRouter()
const phone = ref('')
const password = ref('')
const smsCode = ref('')
const countdown = ref(0)
const sending = ref(false)
const submitting = ref(false)
const smsHint = ref('')
let timer: ReturnType<typeof setInterval> | undefined

const canSend = computed(() => /^1\d{10}$/.test(phone.value) && countdown.value === 0 && !sending.value)

async function handleSendSms() {
  if (!/^1\d{10}$/.test(phone.value)) {
    showToast('请输入正确的 11 位手机号')
    return
  }
  sending.value = true
  try {
    const result = await sendSmsCode(phone.value)
    countdown.value = 60
    timer = setInterval(() => {
      countdown.value -= 1
      if (countdown.value <= 0 && timer) {
        clearInterval(timer)
        timer = undefined
      }
    }, 1000)
    smsHint.value = result.devCode ? `演示验证码：${result.devCode}` : '验证码已发送'
  } catch (error) {
    showToast(errorMessage(error))
  } finally {
    sending.value = false
  }
}

async function handleSubmit() {
  if (!/^1\d{10}$/.test(phone.value)) {
    showToast('请输入正确的 11 位手机号')
    return
  }
  if (password.value.length < 6) {
    showToast('密码至少 6 位')
    return
  }
  if (!/^\d{6}$/.test(smsCode.value)) {
    showToast('请输入 6 位短信验证码')
    return
  }
  submitting.value = true
  try {
    await register(phone.value, password.value, smsCode.value)
    await showDialog({
      title: '注册成功',
      message: '账号已提交，等待管理员审核通过后即可登录。',
      confirmButtonText: '返回登录'
    })
    await router.replace('/login')
  } catch (error) {
    showToast(errorMessage(error))
  } finally {
    submitting.value = false
  }
}

onBeforeUnmount(() => {
  if (timer) clearInterval(timer)
})
</script>

<template>
  <div class="login register-page">
    <div class="lg-logo">安</div>
    <h2>注册业务员账号</h2>
    <div class="lg-sub">注册后需管理员在 Web 管理后台审核通过才能登录</div>

    <div class="fi">
      <label>手机号 *</label>
      <input v-model="phone" type="tel" maxlength="11" placeholder="用作登录账号" autocomplete="tel" />
    </div>
    <div class="fi">
      <label>密码 *</label>
      <input v-model="password" type="password" maxlength="32" placeholder="至少 6 位" autocomplete="new-password" />
    </div>
    <div class="fi">
      <label>短信验证码 *</label>
      <div class="code-row">
        <input v-model="smsCode" type="text" inputmode="numeric" maxlength="6" placeholder="6 位验证码" />
        <button class="btn mini ghost code-btn" type="button" :disabled="!canSend" @click="handleSendSms">
          {{ countdown > 0 ? `重新发送 ${countdown}s` : sending ? '发送中…' : '获取验证码' }}
        </button>
      </div>
    </div>
    <p v-if="smsHint" class="sms-hint">{{ smsHint }}</p>

    <button class="btn" type="button" :disabled="submitting" @click="handleSubmit">
      {{ submitting ? '提交中…' : '提交审核' }}
    </button>

    <div class="lg-tip">已有账号？<a @click="router.back()">返回登录</a></div>
  </div>
</template>

<style scoped>
.register-page {
  --ink2: var(--ink-2);
  --ink3: var(--ink-3);
  min-height: 100vh;
  justify-content: center;
  padding: 40px 28px;
  background: var(--bg);
}

.lg-logo {
  width: 66px;
  height: 66px;
  border-radius: 20px;
  background: linear-gradient(135deg, var(--brand), var(--brand-2));
  display: flex;
  align-items: center;
  justify-content: center;
  margin: 0 auto 14px;
  color: #fff;
  font-size: 26px;
  font-weight: 800;
}

.login h2 {
  margin: 0 0 4px;
  text-align: center;
  font-size: 20px;
  color: var(--ink);
}

.login .lg-sub {
  text-align: center;
  font-size: 12px;
  color: var(--ink-3);
  margin-bottom: 22px;
}

.code-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.code-row input {
  flex: 1;
  min-width: 0;
  width: auto;
}

.code-btn {
  flex-shrink: 0;
  margin: 0;
  padding: 9px 10px;
  font-size: 12px;
}

.code-btn:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

.sms-hint {
  margin: -2px 0 10px;
  font-size: 12px;
  color: var(--brand);
}

.btn:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

.lg-tip a {
  color: var(--brand);
}
</style>
