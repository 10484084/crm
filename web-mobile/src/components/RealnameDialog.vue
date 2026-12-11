<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'
import { errorMessage } from '@/api/http'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const auth = useAuthStore()

const visible = ref(false)
const realName = ref('')
const idCard = ref('')
const submitting = ref(false)

watch(
  () => auth.needRealname,
  (need) => {
    visible.value = need
  },
  { immediate: true }
)

const canSubmit = computed(() => realName.value.trim().length > 0 && /^\d{17}[\dXx]$/.test(idCard.value))

async function submit() {
  if (!realName.value.trim()) {
    showToast('请输入真实姓名')
    return
  }
  if (!/^\d{17}[\dXx]$/.test(idCard.value)) {
    showToast('请输入正确的 18 位身份证号')
    return
  }
  submitting.value = true
  try {
    await auth.submitRealname(realName.value.trim(), idCard.value.toUpperCase())
    showToast('实名认证成功')
    visible.value = false
  } catch (error) {
    showToast(errorMessage(error))
  } finally {
    submitting.value = false
  }
}

async function exitLogin() {
  await auth.logout()
  visible.value = false
  await router.replace('/login')
}
</script>

<template>
  <van-dialog
    v-model:show="visible"
    title="实名认证"
    :show-cancel-button="false"
    :show-confirm-button="false"
    :close-on-click-overlay="false"
    class="realname-dialog"
  >
    <div class="content">
      <p class="tip">根据业务要求，首次登录需完成实名认证后才能使用系统功能。</p>
      <van-field v-model="realName" label="真实姓名" placeholder="请输入真实姓名" maxlength="20" />
      <van-field v-model="idCard" label="身份证号" placeholder="请输入 18 位身份证号" maxlength="18" />
      <p class="privacy">身份证号仅用于身份核验，加密存储并脱敏展示。</p>
      <div class="actions">
        <van-button plain round class="exit" @click="exitLogin">退出登录</van-button>
        <van-button type="primary" round :disabled="!canSubmit" :loading="submitting" @click="submit">
          提交认证
        </van-button>
      </div>
    </div>
  </van-dialog>
</template>

<style scoped>
.content {
  padding: 10px 18px 22px;
}

.tip {
  margin: 6px 0 14px;
  font-size: 13px;
  line-height: 1.6;
  color: var(--ink-2);
}

.privacy {
  margin: 12px 0 0;
  font-size: 11px;
  color: var(--ink-3);
}

.actions {
  display: flex;
  gap: 10px;
  margin-top: 20px;
}

.actions .van-button {
  flex: 1;
}

.exit {
  color: var(--ink-2);
}
</style>
