<script setup lang="ts">
import { computed, nextTick, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showToast } from 'vant'
import PageBar from '@/components/PageBar.vue'
import { fetchCustomers } from '@/api/business'
import { errorMessage } from '@/api/http'
import type { CustomerView } from '@/types/api'

const route = useRoute()
const router = useRouter()
const pickMode = route.path === '/map/pick'
const mapBox = ref<HTMLElement>()
const customers = ref<CustomerView[]>([])
const loading = ref(false)
const mapFailed = ref(false)
const mapKey = (import.meta as unknown as { env: Record<string, string | undefined> }).env.VITE_TENCENT_MAP_KEY
const selected = ref({
  lat: 36.8157,
  lng: 118.0934,
  address: '淄博市中心城区'
})
let mapInstance: any = null

const locatedCustomers = computed(() =>
  customers.value.filter(customer => typeof customer.lat === 'number' && typeof customer.lng === 'number')
)

async function loadCustomers() {
  loading.value = true
  try {
    const result = await fetchCustomers({ page: 1, size: 100 })
    customers.value = result.list
  } catch (error) {
    showToast(errorMessage(error))
  } finally {
    loading.value = false
  }
}

function loadTencentMap(): Promise<any> {
  const global = window as unknown as { TMap?: any }
  if (global.TMap) return Promise.resolve(global.TMap)
  return new Promise((resolve, reject) => {
    const script = document.createElement('script')
    script.src = `https://map.qq.com/api/gljs?v=1.exp&key=${mapKey}`
    script.onload = () => resolve(global.TMap)
    script.onerror = reject
    document.head.appendChild(script)
  })
}

function renderMarkers(TMap: any) {
  if (!locatedCustomers.value.length) return
  const geos = locatedCustomers.value.map(customer => ({
    id: String(customer.id),
    position: new TMap.LatLng(customer.lat, customer.lng),
    title: customer.name
  }))
  new TMap.MultiMarker({
    map: mapInstance,
    styles: { default: new TMap.MarkerStyle({ width: 30, height: 40, anchor: { x: 15, y: 40 } }) },
    geometries: geos
  })
}

async function initMap() {
  if (!mapKey) {
    mapFailed.value = true
    return
  }
  await nextTick()
  if (!mapBox.value) return
  try {
    const TMap = await loadTencentMap()
    const center = locatedCustomers.value[0]
      ? new TMap.LatLng(locatedCustomers.value[0].lat, locatedCustomers.value[0].lng)
      : new TMap.LatLng(selected.value.lat, selected.value.lng)
    mapInstance = new TMap.Map(mapBox.value, { center, zoom: 12 })
    renderMarkers(TMap)
    if (pickMode) {
      mapInstance.on('click', (event: any) => {
        const point = event.latLng
        selected.value = {
          lat: Number(point.getLat().toFixed(6)),
          lng: Number(point.getLng().toFixed(6)),
          address: `${Number(point.getLat().toFixed(6))}, ${Number(point.getLng().toFixed(6))}`
        }
      })
    }
  } catch {
    mapFailed.value = true
  }
}

function useLocated(customer: CustomerView) {
  selected.value = {
    lat: Number(customer.lat),
    lng: Number(customer.lng),
    address: `${customer.district || ''}${customer.address || customer.name}`.trim()
  }
}

function savePick() {
  localStorage.setItem('anfu_customer_location', JSON.stringify(selected.value))
  showToast('已选择位置')
  router.replace('/customers?create=1')
}

onMounted(() => {
  loadCustomers().then(initMap)
})
</script>

<template>
  <PageBar :title="pickMode ? '选择位置' : '地图线路'" back />
  <div class="screen map-page">
    <div class="card map-card">
      <div v-if="pickMode" class="pick-bar">
        <div class="pick-head">
          <span class="pick-tip">点击地图选择门店精准位置</span>
          <div class="pick-ops">
            <button class="btn mini ghost" type="button" @click="router.back()">取消</button>
            <button class="btn mini" type="button" @click="savePick">确认位置</button>
          </div>
        </div>
        <div class="pick-fields">
          <div class="fi">
            <label>地址</label>
            <input v-model="selected.address" maxlength="200" placeholder="请输入或选择地址" />
          </div>
          <div class="pick-coords">
            <div class="fi">
              <label>纬度</label>
              <input v-model.number="selected.lat" type="number" step="0.000001" placeholder="例如 36.815700" />
            </div>
            <div class="fi">
              <label>经度</label>
              <input v-model.number="selected.lng" type="number" step="0.000001" placeholder="例如 118.093400" />
            </div>
          </div>
        </div>
      </div>

      <div v-show="!mapFailed" ref="mapBox" class="map-box" />

      <div v-if="mapFailed" class="map-tip">
        未检测到地图服务配置，已切换为客户位置列表；选点时可手动输入经纬度。
      </div>

      <div v-else-if="!pickMode" class="route-box">
        <div class="route-head">
          <div>
            <b>今日地推线路</b>
            <div class="route-sub">{{ locatedCustomers.length }} 个门店 · 按定位顺序排列</div>
          </div>
          <span class="pill">{{ locatedCustomers.length }} 家已定位</span>
        </div>
        <div class="divider" />
        <button
          v-for="(customer, index) in locatedCustomers"
          :key="customer.id"
          class="row route-step"
          type="button"
          @click="router.push(`/customers/${customer.id}`)"
        >
          <div class="ic route-index">{{ index + 1 }}</div>
          <div class="body">
            <div class="t">{{ customer.name }}</div>
            <div class="d">{{ customer.district || '其他' }} {{ customer.address || '未填写地址' }}</div>
          </div>
          <div class="right">
            <span class="tag green">已定位</span>
            <div class="d coord">{{ Number(customer.lat).toFixed(6) }}, {{ Number(customer.lng).toFixed(6) }}</div>
          </div>
        </button>
        <div v-if="!loading && locatedCustomers.length === 0" class="empty">
          暂无已定位客户，可在新建客户时使用地图选点
        </div>
      </div>
    </div>

    <div v-if="loading" class="loading">
      <van-loading size="20px">加载客户位置中...</van-loading>
    </div>

    <div v-if="mapFailed" class="card fallback-card">
      <div class="fallback-head">
        <b>客户位置</b>
        <span class="fallback-count">{{ locatedCustomers.length }} 家已定位</span>
      </div>
      <button
        v-for="customer in locatedCustomers"
        :key="customer.id"
        class="row fallback-row"
        type="button"
        @click="router.push(`/customers/${customer.id}`)"
      >
        <div class="ic"><van-icon name="shop-o" /></div>
        <div class="body">
          <div class="t">{{ customer.name }}</div>
          <div class="d">{{ customer.district || '其他' }} {{ customer.address || '未填写地址' }}</div>
          <div class="d coord">{{ Number(customer.lat).toFixed(6) }}, {{ Number(customer.lng).toFixed(6) }}</div>
        </div>
      </button>
      <div v-if="!loading && locatedCustomers.length === 0" class="empty">
        暂无已定位客户，可在新建客户时使用地图选点
      </div>
    </div>
  </div>
</template>

<style scoped>
.map-page {
  padding: 14px 14px calc(24px + env(safe-area-inset-bottom));
}

.map-card {
  padding: 8px;
  margin-bottom: 12px;
}

.map-box {
  width: 100%;
  height: 360px;
  border-radius: 12px;
  overflow: hidden;
  background: #e8eef5;
}

.map-tip {
  background: var(--brand-soft);
  border: 1px solid #ffd9b3;
  border-radius: 12px;
  padding: 10px 12px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--ink2);
}

.pick-bar {
  background: #fff7ef;
  border: 1px solid #ffd9b3;
  border-radius: 12px;
  padding: 10px 12px;
  margin-bottom: 8px;
}

.pick-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.pick-tip {
  font-size: 12px;
  color: var(--ink2);
}

.pick-ops {
  display: flex;
  gap: 6px;
  flex-shrink: 0;
}

.pick-fields {
  margin-top: 8px;
}

.pick-fields .fi {
  margin-bottom: 8px;
}

.pick-fields .fi:last-child {
  margin-bottom: 0;
}

.pick-fields input {
  padding: 8px 10px;
  font-size: 13px;
}

.pick-coords {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
}

.route-box {
  background: #fff;
  border-radius: 10px;
  padding: 10px 12px;
  margin-top: 10px;
  font-size: 12px;
}

.route-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.route-head b {
  font-size: 13px;
}

.route-sub {
  color: var(--ink3);
  font-size: 11px;
  margin-top: 3px;
}

.route-step {
  cursor: pointer;
  padding: 9px 0;
}

.route-step:last-of-type {
  border-bottom: none;
}

.route-step .ic.route-index {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  font-size: 12px;
  font-weight: 700;
}

.route-step .right {
  max-width: 104px;
}

.coord {
  font-size: 10px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.loading {
  display: flex;
  justify-content: center;
  padding: 10px 0;
  color: var(--ink3);
  font-size: 12px;
}

.loading :deep(.van-loading__text) {
  font-size: 12px;
  color: var(--ink3);
}

.fallback-card {
  padding: 4px 14px;
}

.fallback-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 0;
  border-bottom: 1px solid var(--line);
}

.fallback-head b {
  font-size: 14px;
}

.fallback-count {
  font-size: 11px;
  color: var(--ink3);
}

.fallback-row {
  align-items: flex-start;
  padding: 12px 0;
  cursor: pointer;
}
</style>
