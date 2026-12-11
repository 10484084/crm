<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'
import { fetchProductGroups, fetchProducts } from '@/api/business'
import { errorMessage } from '@/api/http'
import type { ProductGroup, ProductView } from '@/types/api'
import PageBar from '@/components/PageBar.vue'

const router = useRouter()
const groups = ref<ProductGroup[]>([])
const products = ref<ProductView[]>([])
const activeGroup = ref<number | undefined>(undefined)
const keyword = ref('')
const loading = ref(false)
const total = ref(0)

const modeLabels: Record<string, string> = {
  ONE_TIME: '一次性',
  YEARLY: '年费制',
  BUYOUT: '买断制'
}

async function loadGroups() {
  try {
    groups.value = await fetchProductGroups()
  } catch (error) {
    showToast(errorMessage(error))
  }
}

async function loadProducts() {
  loading.value = true
  try {
    const result = await fetchProducts({
      groupId: activeGroup.value,
      keyword: keyword.value.trim() || undefined,
      page: 1,
      size: 100
    })
    products.value = result.list
    total.value = result.total
  } catch (error) {
    showToast(errorMessage(error))
  } finally {
    loading.value = false
  }
}

function selectGroup(id?: number) {
  activeGroup.value = id
  loadProducts()
}

let timer: ReturnType<typeof setTimeout> | undefined
watch(keyword, () => {
  if (timer) clearTimeout(timer)
  timer = setTimeout(loadProducts, 300)
})

onMounted(async () => {
  await loadGroups()
  await loadProducts()
})

onBeforeUnmount(() => {
  if (timer) clearTimeout(timer)
})
</script>

<template>
  <PageBar title="商品" back />
  <div class="screen products-page">
    <label class="search">
      <van-icon name="search" />
      <input v-model="keyword" type="search" enterkeyhint="search" placeholder="搜索商品 / 型号" />
    </label>

    <div class="chips">
      <button
        type="button"
        class="chip"
        :class="{ on: activeGroup === undefined }"
        @click="selectGroup(undefined)"
      >
        全部
      </button>
      <button
        v-for="group in groups"
        :key="group.id"
        type="button"
        class="chip"
        :class="{ on: activeGroup === group.id }"
        @click="selectGroup(group.id)"
      >
        {{ group.name }}
      </button>
    </div>

    <div class="card product-card">
      <div v-if="loading" class="loading">
        <van-loading size="22px">加载中...</van-loading>
      </div>
      <template v-else>
        <div class="count">共 {{ total }} 件商品</div>

        <div v-for="product in products" :key="product.id" class="product-item">
          <input :id="`pd-${product.id}`" class="pd-toggle" type="checkbox" />

          <label
            class="row"
            :class="{ done: product.status === 'DISABLED' }"
            :for="`pd-${product.id}`"
          >
            <div class="ic">
              <van-icon name="goods-collect-o" size="18" />
            </div>
            <div class="body">
              <div class="t">{{ product.name }}</div>
              <div class="d">
                {{ [product.brandCn, product.brandEn, product.model].filter(Boolean).join(' · ') || '暂无品牌型号' }}
                · {{ modeLabels[product.mode] || product.mode }}
              </div>
            </div>
            <div class="right">
              <div class="amt">¥{{ Number(product.price).toFixed(2) }}</div>
              <div class="unit">/{{ product.unit || '件' }}</div>
              <span class="tag" :class="product.status === 'DISABLED' ? 'gray' : 'green'">
                {{ product.status === 'DISABLED' ? '停用' : '在售' }}
              </span>
            </div>
          </label>

          <div class="mask">
            <label class="mask-hit" :for="`pd-${product.id}`" aria-label="关闭详情"></label>
            <div class="sheet">
              <div class="sheet-head">
                <h3>{{ product.name }}</h3>
                <span class="tag" :class="product.status === 'DISABLED' ? 'gray' : 'green'">
                  {{ product.status === 'DISABLED' ? '停用' : '在售' }}
                </span>
              </div>
              <div class="hint">
                {{ [product.brandCn, product.brandEn, product.model].filter(Boolean).join(' · ') || '暂无品牌型号' }}
                · {{ modeLabels[product.mode] || product.mode }}
              </div>

              <div class="kv">
                <span class="k">所属分组</span>
                <span class="v">{{ product.groupName || '未分组' }}</span>
              </div>
              <div class="kv">
                <span class="k">计价方式</span>
                <span class="v">{{ modeLabels[product.mode] || product.mode }}</span>
              </div>
              <div class="kv">
                <span class="k">单位</span>
                <span class="v">{{ product.unit || '件' }}</span>
              </div>
              <div class="kv">
                <span class="k">售价</span>
                <span class="v price">¥{{ Number(product.price).toFixed(2) }}</span>
              </div>
              <div v-if="product.cost !== undefined && product.cost !== null" class="kv">
                <span class="k">成本</span>
                <span class="v">¥{{ Number(product.cost).toFixed(2) }}</span>
              </div>
              <div v-if="product.channelPrice !== undefined && product.channelPrice !== null" class="kv">
                <span class="k">渠道价</span>
                <span class="v">¥{{ Number(product.channelPrice).toFixed(2) }}</span>
              </div>
              <div v-if="product.vas?.length" class="kv">
                <span class="k">增值服务</span>
                <span class="v">{{ product.vas.map((v) => v.name).join('、') }}</span>
              </div>
              <div v-if="product.specs?.length" class="kv">
                <span class="k">规格</span>
                <span class="v">
                  {{ product.specs.map((s) => (s.specValue ? `${s.name} ${s.specValue}` : s.name)).join('、') }}
                </span>
              </div>
              <div v-if="product.tag" class="kv">
                <span class="k">标签</span>
                <span class="v">{{ product.tag }}</span>
              </div>
              <div v-if="product.remark" class="kv">
                <span class="k">备注</span>
                <span class="v">{{ product.remark }}</span>
              </div>

              <div class="actions">
                <label class="btn ghost" :for="`pd-${product.id}`">关闭</label>
              </div>
            </div>
          </div>
        </div>

        <div v-if="products.length === 0" class="empty">该分类暂无在售商品</div>
      </template>
    </div>
  </div>
</template>

<style scoped>
.products-page {
  min-height: 100vh;
  padding-bottom: 24px;
}

.search {
  margin-bottom: 12px;
}

.search .van-icon {
  font-size: 15px;
  color: var(--ink3);
}

.search input {
  font-size: 13px;
}

.product-card {
  padding: 0 14px;
}

.loading {
  display: flex;
  justify-content: center;
  padding: 36px 0;
}

.count {
  padding-top: 12px;
  font-size: 11px;
  color: var(--ink3);
}

.product-item {
  position: relative;
}

.pd-toggle {
  position: absolute;
  width: 0;
  height: 0;
  opacity: 0;
  pointer-events: none;
}

.pd-toggle:checked ~ .mask {
  display: flex;
}

.row {
  cursor: pointer;
}

.row .body {
  flex: 1;
  min-width: 0;
}

.row .right {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 2px;
}

.row .right .amt {
  font-size: 14px;
  color: var(--brand);
}

.row .right .unit {
  font-size: 10px;
  color: var(--ink3);
}

.row .right .tag {
  margin-top: 2px;
}

.mask-hit {
  position: absolute;
  inset: 0;
}

.sheet {
  position: relative;
  z-index: 1;
}

.sheet-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 4px;
}

.sheet-head h3 {
  flex: 1;
  margin: 0;
}

.sheet .kv .v.price {
  color: var(--brand);
}

.sheet .kv .v {
  max-width: 68%;
  text-align: right;
  word-break: break-all;
}
</style>
