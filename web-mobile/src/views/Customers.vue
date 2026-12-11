<script setup lang="ts">
import { onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showToast } from 'vant'
import { createCustomer, fetchCustomers } from '@/api/business'
import { ApiError, errorMessage } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import type { CustomerCounts, CustomerView } from '@/types/api'
import PageBar from '@/components/PageBar.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const status = ref(typeof route.query.status === 'string' ? route.query.status : 'ALL')
const keyword = ref('')
const list = ref<CustomerView[]>([])
const counts = ref<CustomerCounts>({ all: 0, following: 0, pendingSign: 0, signed: 0, abandoned: 0 })
const total = ref(0)
const page = ref(1)
const size = 20
const loading = ref(false)
const finished = ref(false)
const loadedOnce = ref(false)

const tabs = [
  { key: 'ALL', label: '全部', count: () => counts.value.all },
  { key: 'FOLLOWING', label: '跟进中', count: () => counts.value.following },
  { key: 'PENDING_SIGN', label: '待签约', count: () => counts.value.pendingSign },
  { key: 'SIGNED', label: '已签约', count: () => counts.value.signed },
  { key: 'ABANDONED', label: '已放弃', count: () => counts.value.abandoned }
]

const statusLabels: Record<string, string> = {
  FOLLOWING: '跟进中',
  PENDING_SIGN: '待签约',
  SIGNED: '已签约',
  ABANDONED: '已放弃'
}

async function loadPage(reset = false) {
  if (loading.value) return
  loading.value = true
  try {
    const result = await fetchCustomers({
      status: status.value === 'ALL' ? undefined : status.value,
      keyword: keyword.value.trim() || undefined,
      page: page.value,
      size
    })
    counts.value = result.counts
    total.value = result.total
    if (reset) {
      list.value = result.list
    } else {
      list.value = [...list.value, ...result.list]
    }
    finished.value = list.value.length >= result.total
    page.value += 1
    loadedOnce.value = true
  } catch (error) {
    showToast(errorMessage(error))
    finished.value = true
  } finally {
    loading.value = false
  }
}

function reload() {
  page.value = 1
  list.value = []
  finished.value = false
  loadedOnce.value = false
  loadPage(true)
}

let keywordTimer: ReturnType<typeof setTimeout> | undefined
watch(keyword, () => {
  if (keywordTimer) clearTimeout(keywordTimer)
  keywordTimer = setTimeout(reload, 300)
})
watch(status, reload)

const showCreate = ref(route.query.create === '1')
const form = reactive({
  name: '',
  contact: '',
  phone: '',
  address: '',
  lat: '',
  lng: '',
  summary: ''
})
const duplicateTip = ref(false)
const confirmDuplicate = ref(false)
const submitting = ref(false)

function openCreate() {
  form.name = ''
  form.contact = ''
  form.phone = ''
  form.address = ''
  form.lat = ''
  form.lng = ''
  form.summary = ''
  duplicateTip.value = false
  confirmDuplicate.value = false
  showCreate.value = true
}

function applySelectedLocation() {
  const raw = localStorage.getItem('anfu_customer_location')
  openCreate()
  if (!raw) return
  try {
    const location = JSON.parse(raw) as { lat?: number; lng?: number; address?: string }
    form.lat = location.lat ? String(location.lat) : ''
    form.lng = location.lng ? String(location.lng) : ''
    if (location.address && !form.address) {
      form.address = location.address
    }
    localStorage.removeItem('anfu_customer_location')
  } catch {
    localStorage.removeItem('anfu_customer_location')
  }
}

async function submitCreate() {
  if (!form.name.trim()) {
    showToast('请输入门店名称')
    return
  }
  submitting.value = true
  try {
    await createCustomer({
      name: form.name.trim(),
      contact: form.contact.trim() || undefined,
      phone: form.phone.trim() || undefined,
      address: form.address.trim() || undefined,
      lat: form.lat ? Number(form.lat) : undefined,
      lng: form.lng ? Number(form.lng) : undefined,
      summary: form.summary.trim() || undefined,
      source: '手工创建',
      confirmDuplicate: confirmDuplicate.value
    })
    showToast('客户创建成功')
    showCreate.value = false
    duplicateTip.value = false
    confirmDuplicate.value = false
    reload()
  } catch (error) {
    if (error instanceof ApiError && error.code === 409) {
      duplicateTip.value = true
      confirmDuplicate.value = true
      showToast('已存在同名客户，再次保存即可确认')
    } else {
      showToast(errorMessage(error))
    }
  } finally {
    submitting.value = false
  }
}

function maskPhone(phone?: string) {
  return phone || '未填写电话'
}

onMounted(() => {
  if (route.query.create === '1') {
    applySelectedLocation()
  }
  reload()
})

onBeforeUnmount(() => {
  if (keywordTimer) clearTimeout(keywordTimer)
})
</script>

<template>
  <PageBar title="客户" :sub="`共 ${total} 家客户`" />
  <div class="screen customers-screen">
    <div class="cust-layout">
      <div class="cust-rail">
        <div
          v-for="item in tabs"
          :key="item.key"
          class="chip"
          :class="{ on: status === item.key }"
          @click="status = item.key"
        >
          <span>{{ item.label }}</span>
          <span class="cnt">{{ item.count() }}</span>
        </div>
      </div>

      <div class="cust-main">
        <div class="search">
          <van-icon name="search" />
          <input v-model="keyword" type="search" placeholder="搜索客户名称 / 联系人 / 电话" />
        </div>

        <div class="card">
          <van-list
            v-model:loading="loading"
            :finished="finished"
            finished-text="没有更多了"
            :immediate-check="false"
            @load="loadPage(false)"
          >
            <div
              v-for="customer in list"
              :key="customer.id"
              class="row"
              @click="router.push(`/customers/${customer.id}`)"
            >
              <div class="ic">
                <van-icon name="shop-o" />
              </div>
              <div class="body">
                <div class="t">
                  {{ customer.name }}
                  <span v-if="auth.isAdmin" class="tag cyan owner-tag">
                    {{ customer.ownerName || '未归属' }}
                  </span>
                </div>
                <div class="d">{{ customer.district || '其他' }} {{ customer.address || '未填写地址' }}</div>
                <div class="d">{{ customer.contact || '未填写联系人' }} · {{ maskPhone(customer.phone) }}</div>
              </div>
              <div class="right">
                <span
                  class="tag"
                  :class="{ FOLLOWING: 'blue', PENDING_SIGN: 'orange', SIGNED: 'green', ABANDONED: 'gray' }[customer.status]"
                >
                  {{ statusLabels[customer.status] }}
                </span>
                <div class="d">{{ customer.summary || '暂无跟进记录' }}</div>
              </div>
            </div>
          </van-list>

          <div v-if="loadedOnce && !loading && list.length === 0" class="empty">
            暂无客户，点击右下角新建或去公海认领
            <div class="empty-action">
              <van-button size="small" round type="primary" plain @click="router.push('/leads')">
                去公海线索
              </van-button>
            </div>
          </div>
        </div>
      </div>
    </div>

    <button class="fab" type="button" aria-label="新建客户" @click="openCreate">+</button>

    <van-popup v-model:show="showCreate" position="bottom" round class="create-popup">
      <div class="sheet">
        <h3>新建客户</h3>
        <van-field v-model="form.name" label="门店名称" placeholder="请输入门店名称" maxlength="100" required />
        <van-field v-model="form.contact" label="联系人" placeholder="请输入联系人" maxlength="20" />
        <van-field v-model="form.phone" label="联系电话" type="tel" maxlength="20" placeholder="请输入联系电话" />
        <van-field v-model="form.address" label="地址" type="textarea" rows="2" autosize placeholder="请输入详细地址" maxlength="200" />
        <van-button
          size="small"
          plain
          icon="location-o"
          class="map-btn"
          @click="router.push('/map/pick')"
        >
          地图选点
        </van-button>
        <div class="coord-row">
          <van-field v-model="form.lat" type="number" label="纬度" placeholder="选填，来自地图选点" />
          <van-field v-model="form.lng" type="number" label="经度" placeholder="选填，来自地图选点" />
        </div>
        <van-field v-model="form.summary" label="备注" type="textarea" rows="2" autosize placeholder="首次接触情况（选填）" maxlength="200" />
        <div v-if="duplicateTip" class="duplicate-tip">
          已存在同名客户，确认不是重复录入后再次点击保存。
        </div>
        <van-button
          type="primary"
          block
          round
          :loading="submitting"
          class="submit-btn"
          @click="submitCreate"
        >
          {{ confirmDuplicate ? '确认保存' : '保存客户' }}
        </van-button>
      </div>
    </van-popup>
  </div>
</template>

<style scoped>
.customers-screen {
  padding: 14px 14px calc(88px + env(safe-area-inset-bottom));
}

.cust-rail .chip {
  cursor: pointer;
}

.cust-main .row {
  cursor: pointer;
}

.cust-main .row .right {
  max-width: 96px;
}

.cust-main .row .right .d {
  font-size: 10px;
}

.owner-tag {
  margin-left: 4px;
  vertical-align: 1px;
}

.empty-action {
  margin-top: 12px;
}

.create-popup {
  max-height: 86vh;
}

.create-popup :deep(.sheet) {
  padding: 20px 16px 28px;
}

.create-popup :deep(.sheet h3) {
  margin: 0 0 12px;
  font-size: 17px;
  text-align: center;
}

.create-popup :deep(.map-btn) {
  margin: 6px 0 6px 16px;
  color: var(--brand);
}

.create-popup :deep(.duplicate-tip) {
  margin-top: 12px;
  padding: 10px 12px;
  border-radius: 8px;
  background: #fffbeb;
  color: #b45309;
  font-size: 12px;
  line-height: 1.6;
}

.create-popup :deep(.submit-btn) {
  margin-top: 18px;
}
</style>
