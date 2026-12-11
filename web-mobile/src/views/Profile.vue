<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'
import { changePassword, changePhone, fetchMe, sendSmsCode } from '@/api/auth'
import { USER_KEY, errorMessage } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import PageBar from '@/components/PageBar.vue'

const router = useRouter()
const auth = useAuthStore()

const showPassword = ref(false)
const oldPassword = ref('')
const newPassword = ref('')
const passwordSubmitting = ref(false)

const showPhone = ref(false)
const newPhone = ref('')
const phoneCode = ref('')
const phoneSending = ref(false)
const phoneSubmitting = ref(false)

const roleLabel = computed(() => (auth.user?.role === 'ADMIN' ? '移动端管理员' : '业务员'))
const verifyLabel = computed(() => (auth.user?.idVerified ? '已实名认证' : '未实名认证'))

async function submitPassword() {
  if (!oldPassword.value) {
    showToast('请输入原密码')
    return
  }
  if (newPassword.value.length < 6) {
    showToast('新密码至少 6 位')
    return
  }
  passwordSubmitting.value = true
  try {
    await changePassword(oldPassword.value, newPassword.value)
    showToast('密码已修改，请重新登录')
    showPassword.value = false
    await auth.logout()
    await router.replace('/login')
  } catch (error) {
    showToast(errorMessage(error))
  } finally {
    passwordSubmitting.value = false
  }
}

async function sendPhoneCode() {
  if (!/^1\d{10}$/.test(newPhone.value)) {
    showToast('请输入正确的 11 位手机号')
    return
  }
  phoneSending.value = true
  try {
    const result = await sendSmsCode(newPhone.value)
    showToast(result.devCode ? `演示验证码：${result.devCode}` : '验证码已发送')
  } catch (error) {
    showToast(errorMessage(error))
  } finally {
    phoneSending.value = false
  }
}

async function submitPhone() {
  if (!/^1\d{10}$/.test(newPhone.value)) {
    showToast('请输入正确的 11 位手机号')
    return
  }
  if (!/^\d{6}$/.test(phoneCode.value)) {
    showToast('请输入 6 位短信验证码')
    return
  }
  phoneSubmitting.value = true
  try {
    await changePhone(newPhone.value, phoneCode.value)
    const user = await fetchMe()
    auth.user = user
    localStorage.setItem(USER_KEY, JSON.stringify(user))
    showPhone.value = false
    newPhone.value = ''
    phoneCode.value = ''
    showToast('手机号已更新')
  } catch (error) {
    showToast(errorMessage(error))
  } finally {
    phoneSubmitting.value = false
  }
}

async function handleLogout() {
  await auth.logout()
  await router.replace('/login')
}
</script>

<template>
  <PageBar title="我的" />
  <div class="screen profile-page">
    <div class="card info-card">
      <div class="avatar">{{ auth.user?.name?.slice(0, 1) || '安' }}</div>
      <div class="identity">
        <div class="name-line">
          <span class="name">{{ auth.user?.name || '未登录' }}</span>
          <span class="tag" :class="auth.user?.idVerified ? 'green' : 'orange'">{{ verifyLabel }}</span>
        </div>
        <div class="meta">{{ auth.user?.phone || '未绑定手机号' }}</div>
        <div class="meta">{{ roleLabel }}</div>
      </div>
    </div>

    <div class="card">
      <div class="card-title">账号管理</div>
      <button class="row" type="button" @click="showPassword = true">
        <div class="ic"><van-icon name="lock" /></div>
        <div class="body">
          <div class="t">修改密码</div>
          <div class="d">修改后需重新登录</div>
        </div>
        <van-icon name="arrow" class="arrow" />
      </button>
      <button class="row" type="button" @click="showPhone = true">
        <div class="ic"><van-icon name="phone-o" /></div>
        <div class="body">
          <div class="t">修改手机号</div>
          <div class="d">当前 {{ auth.user?.phone || '未绑定' }}</div>
        </div>
        <van-icon name="arrow" class="arrow" />
      </button>
      <button class="row logout-row" type="button" @click="handleLogout">
        <div class="ic"><van-icon name="revoke" /></div>
        <div class="body">
          <div class="t">退出登录</div>
          <div class="d">退出后需重新输入账号密码</div>
        </div>
        <van-icon name="arrow" class="arrow" />
      </button>
    </div>

    <div class="card">
      <div class="card-title">更多功能</div>
      <button class="row" type="button" @click="router.push('/map')">
        <div class="ic"><van-icon name="location-o" /></div>
        <div class="body">
          <div class="t">客户地图</div>
          <div class="d">查看客户分布与位置</div>
        </div>
        <van-icon name="arrow" class="arrow" />
      </button>
      <button class="row" type="button" @click="router.push('/products')">
        <div class="ic"><van-icon name="shop-o" /></div>
        <div class="body">
          <div class="t">商品资料</div>
          <div class="d">商品与价格资料</div>
        </div>
        <van-icon name="arrow" class="arrow" />
      </button>
      <button class="row" type="button" @click="router.push('/quotes')">
        <div class="ic"><van-icon name="bill-o" /></div>
        <div class="body">
          <div class="t">报价管理</div>
          <div class="d">报价单列表与新建</div>
        </div>
        <van-icon name="arrow" class="arrow" />
      </button>
      <button class="row" type="button" @click="router.push('/contracts')">
        <div class="ic"><van-icon name="description" /></div>
        <div class="body">
          <div class="t">合同管理</div>
          <div class="d">合同列表与签署</div>
        </div>
        <van-icon name="arrow" class="arrow" />
      </button>
      <div class="row static-row">
        <div class="ic"><van-icon name="idcard" /></div>
        <div class="body">
          <div class="t">实名认证</div>
          <div class="d">认证状态：{{ verifyLabel }}</div>
        </div>
        <div class="right">
          <span class="tag" :class="auth.user?.idVerified ? 'green' : 'orange'">{{ verifyLabel }}</span>
        </div>
      </div>
    </div>

    <div class="card">
      <div class="card-title">关于</div>
      <div class="row static-row">
        <div class="body">
          <div class="t">公司信息</div>
        </div>
        <div class="right">
          <span class="value">安付信息技术有限公司</span>
        </div>
      </div>
      <div class="row static-row">
        <div class="body">
          <div class="t">系统版本</div>
        </div>
        <div class="right">
          <span class="value">V1.0.0</span>
        </div>
      </div>
    </div>
  </div>

  <div class="mask" :class="{ show: showPassword }" @click.self="showPassword = false">
    <div class="sheet">
      <h3>修改密码</h3>
      <div class="hint">修改成功后需使用新密码重新登录</div>
      <div class="fi">
        <label>原密码</label>
        <input v-model="oldPassword" type="password" placeholder="请输入原密码" />
      </div>
      <div class="fi">
        <label>新密码</label>
        <input v-model="newPassword" type="password" placeholder="至少 6 位" />
      </div>
      <div class="actions">
        <button class="btn ghost" type="button" @click="showPassword = false">取消</button>
        <button class="btn" type="button" :disabled="passwordSubmitting" @click="submitPassword">
          {{ passwordSubmitting ? '提交中…' : '保存并重新登录' }}
        </button>
      </div>
    </div>
  </div>

  <div class="mask" :class="{ show: showPhone }" @click.self="showPhone = false">
    <div class="sheet">
      <h3>修改手机号</h3>
      <div class="hint">需验证新手机号收到的短信验证码</div>
      <div class="fi">
        <label>新手机号</label>
        <input v-model="newPhone" type="tel" maxlength="11" placeholder="请输入新手机号" />
      </div>
      <div class="fi">
        <label>验证码</label>
        <div class="code-row">
          <input v-model="phoneCode" type="digit" maxlength="6" placeholder="6 位验证码" />
          <button class="btn ghost" type="button" :disabled="phoneSending" @click="sendPhoneCode">
            {{ phoneSending ? '发送中…' : '获取验证码' }}
          </button>
        </div>
      </div>
      <div class="actions">
        <button class="btn ghost" type="button" @click="showPhone = false">取消</button>
        <button class="btn" type="button" :disabled="phoneSubmitting" @click="submitPhone">
          {{ phoneSubmitting ? '提交中…' : '确认修改' }}
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.profile-page {
  min-height: 100vh;
  padding-bottom: 24px;
}

.info-card {
  display: flex;
  align-items: center;
  gap: 12px;
}

.avatar {
  width: 52px;
  height: 52px;
  border-radius: 50%;
  background: linear-gradient(135deg, var(--brand), var(--brand2));
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 22px;
  font-weight: 600;
  flex-shrink: 0;
}

.identity {
  flex: 1;
  min-width: 0;
}

.name-line {
  display: flex;
  align-items: center;
  gap: 8px;
}

.name {
  font-size: 16px;
  font-weight: 800;
  color: var(--ink);
}

.meta {
  font-size: 11px;
  color: var(--ink3);
  margin-top: 3px;
}

.card-title {
  font-size: 12px;
  font-weight: 700;
  color: var(--ink3);
  margin-bottom: 2px;
}

.row {
  cursor: pointer;
}

.arrow {
  color: var(--ink3);
  font-size: 14px;
  flex-shrink: 0;
}

.static-row {
  cursor: default;
}

.right .value {
  font-size: 12px;
  color: var(--ink2);
}

.logout-row .ic {
  background: #fee2e2;
  color: var(--danger);
}

.logout-row .t {
  color: var(--danger);
}

.code-row {
  display: flex;
  align-items: stretch;
  gap: 8px;
}

.code-row input {
  flex: 1;
  min-width: 0;
  width: auto;
}

.code-row .btn {
  width: auto;
  margin-top: 0;
  padding: 0 14px;
  font-size: 12px;
  white-space: nowrap;
}

.btn:disabled {
  opacity: 0.6;
}
</style>
