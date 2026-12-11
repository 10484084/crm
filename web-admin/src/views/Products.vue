<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Delete, EditPen, Plus, Refresh, Search } from '@element-plus/icons-vue'
import {
  createGroup,
  createProduct,
  deleteGroup,
  deleteProduct,
  fetchGroups,
  fetchProducts,
  renameGroup,
  updateProduct,
  updateProductPrice,
  updateProductStatus
} from '@/api/business'
import { errorMessage } from '@/api/http'
import type { ProductGroup, ProductView, SaveProductRequest } from '@/types/api'

interface VasForm {
  name: string
  payer: string
  billing: string
  price: number
}

interface SpecForm {
  name: string
  specValue: string
}

interface ProductForm {
  id?: number
  groupId?: number
  name: string
  brandCn: string
  brandEn: string
  model: string
  tag: string
  mode: string
  unit: string
  cost: number
  price: number
  channelPrice?: number
  status: string
  imageUrl: string
  remark: string
  vas: VasForm[]
  specs: SpecForm[]
}

const groups = ref<ProductGroup[]>([])
const activeGroup = ref<number | undefined>(undefined)
const keyword = ref('')
const statusFilter = ref('')
const rows = ref<ProductView[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const loading = ref(false)

const modeLabels: Record<string, string> = {
  ONE_TIME: '一次性',
  YEARLY: '年费制',
  BUYOUT: '买断制'
}

function emptyForm(): ProductForm {
  return {
    groupId: activeGroup.value ?? groups.value[0]?.id,
    name: '',
    brandCn: '',
    brandEn: '',
    model: '',
    tag: '',
    mode: 'ONE_TIME',
    unit: '件',
    cost: 0,
    price: 0,
    channelPrice: undefined,
    status: 'ENABLED',
    imageUrl: '',
    remark: '',
    vas: [],
    specs: []
  }
}

const productForm = reactive<ProductForm>(emptyForm())

async function loadGroups() {
  try {
    groups.value = await fetchGroups()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

async function loadProducts() {
  loading.value = true
  try {
    const result = await fetchProducts({
      groupId: activeGroup.value,
      keyword: keyword.value.trim() || undefined,
      status: statusFilter.value || undefined,
      page: page.value,
      size: size.value
    })
    rows.value = result.list
    total.value = result.total
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    loading.value = false
  }
}

async function refresh() {
  await Promise.all([loadGroups(), loadProducts()])
}

function selectGroup(id?: number) {
  activeGroup.value = id
  page.value = 1
  loadProducts()
}

function search() {
  page.value = 1
  loadProducts()
}

async function addGroup() {
  try {
    const result = await ElMessageBox.prompt('请输入分组名称', '新增分组', {
      confirmButtonText: '创建',
      cancelButtonText: '取消',
      inputValidator: (value) => Boolean(value && value.trim()) || '请输入分组名称'
    })
    await createGroup(result.value.trim())
    ElMessage.success('分组已创建')
    await loadGroups()
  } catch (error) {
    if (error === 'cancel' || error === 'close') return
    ElMessage.error(errorMessage(error))
  }
}

async function rename(group: ProductGroup) {
  try {
    const result = await ElMessageBox.prompt('请输入新的分组名称', '重命名分组', {
      confirmButtonText: '保存',
      cancelButtonText: '取消',
      inputValue: group.name,
      inputValidator: (value) => Boolean(value && value.trim()) || '请输入分组名称'
    })
    await renameGroup(group.id, result.value.trim())
    ElMessage.success('分组已更新')
    await loadGroups()
  } catch (error) {
    if (error === 'cancel' || error === 'close') return
    ElMessage.error(errorMessage(error))
  }
}

async function removeGroup(group: ProductGroup) {
  try {
    await ElMessageBox.confirm(`确定删除分组「${group.name}」？仅空分组可删除。`, '删除分组', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
    await deleteGroup(group.id)
    ElMessage.success('分组已删除')
    if (activeGroup.value === group.id) {
      activeGroup.value = undefined
    }
    await refresh()
  } catch (error) {
    if (error === 'cancel' || error === 'close') return
    ElMessage.error(errorMessage(error))
  }
}

const productVisible = ref(false)
const productFormRef = ref<FormInstance>()
const productRules: FormRules = {
  groupId: [{ required: true, message: '请选择商品分组', trigger: 'change' }],
  name: [{ required: true, message: '请输入商品名称', trigger: 'blur' }],
  price: [{ required: true, message: '请输入零售价', trigger: 'blur' }]
}
const submitting = ref(false)

function openCreate() {
  Object.assign(productForm, emptyForm())
  productVisible.value = true
}

function openEdit(row: ProductView) {
  Object.assign(productForm, {
    id: row.id,
    groupId: row.groupId,
    name: row.name,
    brandCn: row.brandCn ?? '',
    brandEn: row.brandEn ?? '',
    model: row.model ?? '',
    tag: row.tag ?? '',
    mode: row.mode,
    unit: row.unit ?? '件',
    cost: Number(row.cost ?? 0),
    price: Number(row.price ?? 0),
    channelPrice: row.channelPrice ? Number(row.channelPrice) : undefined,
    status: row.status,
    imageUrl: row.imageUrl ?? '',
    remark: row.remark ?? '',
    vas: row.vas.map((item) => ({
      name: item.name,
      payer: item.payer ?? 'ME',
      billing: item.billing ?? '',
      price: Number(item.price ?? 0)
    })),
    specs: row.specs.map((item) => ({ name: item.name, specValue: item.specValue ?? '' }))
  })
  productVisible.value = true
}

function addVas() {
  productForm.vas.push({ name: '', payer: 'ME', billing: '', price: 0 })
}

function addSpec() {
  productForm.specs.push({ name: '', specValue: '' })
}

async function submitProduct() {
  if (!productFormRef.value) return
  const valid = await productFormRef.value.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    const payload: SaveProductRequest = {
      groupId: productForm.groupId!,
      name: productForm.name.trim(),
      brandCn: productForm.brandCn || undefined,
      brandEn: productForm.brandEn || undefined,
      model: productForm.model || undefined,
      tag: productForm.tag || undefined,
      mode: productForm.mode,
      unit: productForm.unit || undefined,
      cost: Number(productForm.cost || 0),
      price: Number(productForm.price),
      channelPrice: productForm.channelPrice ? Number(productForm.channelPrice) : undefined,
      status: productForm.status,
      imageUrl: productForm.imageUrl || undefined,
      remark: productForm.remark || undefined,
      vas: productForm.mode === 'ONE_TIME'
        ? []
        : productForm.vas.filter((item) => item.name.trim())
            .map((item) => ({ name: item.name.trim(), payer: item.payer, billing: item.billing || undefined, price: Number(item.price || 0) })),
      specs: productForm.specs.filter((item) => item.name.trim())
        .map((item) => ({ name: item.name.trim(), specValue: item.specValue || undefined }))
    }
    if (productForm.id) {
      await updateProduct(productForm.id, payload)
      ElMessage.success('商品资料已更新')
    } else {
      await createProduct(payload)
      ElMessage.success('商品已创建')
    }
    productVisible.value = false
    await refresh()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    submitting.value = false
  }
}

const priceVisible = ref(false)
const priceForm = reactive({ id: 0, name: '', cost: 0, price: 0 })
const priceSubmitting = ref(false)

function openPrice(row: ProductView) {
  priceForm.id = row.id
  priceForm.name = row.name
  priceForm.cost = Number(row.cost ?? 0)
  priceForm.price = Number(row.price ?? 0)
  priceVisible.value = true
}

async function submitPrice() {
  if (priceForm.cost > priceForm.price) {
    ElMessage.warning('成本价不能高于零售价')
    return
  }
  priceSubmitting.value = true
  try {
    await updateProductPrice(priceForm.id, priceForm.cost, priceForm.price)
    ElMessage.success('价格已更新')
    priceVisible.value = false
    await loadProducts()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    priceSubmitting.value = false
  }
}

async function toggleStatus(row: ProductView) {
  const target = row.status === 'ENABLED' ? 'DISABLED' : 'ENABLED'
  try {
    await updateProductStatus(row.id, target)
    row.status = target
    ElMessage.success(target === 'ENABLED' ? '商品已上架' : '商品已下架，销售端立即不可见')
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

async function removeProduct(row: ProductView) {
  try {
    await ElMessageBox.confirm(`确定删除商品「${row.name}」？历史单据不受影响。`, '删除商品', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
    await deleteProduct(row.id)
    ElMessage.success('商品已删除')
    await refresh()
  } catch (error) {
    if (error === 'cancel' || error === 'close') return
    ElMessage.error(errorMessage(error))
  }
}

onMounted(refresh)
</script>

<template>
  <div class="products-page">
    <div class="prod-toolbar">
      <div class="prod-actions">
        <button class="btn ghost" type="button" @click="refresh">
          <el-icon><Refresh /></el-icon>
          刷新
        </button>
        <button class="btn ghost" type="button" @click="addGroup">
          <el-icon><Plus /></el-icon>
          新增分组
        </button>
        <button class="btn" type="button" @click="openCreate">
          <el-icon><Plus /></el-icon>
          新增商品
        </button>
      </div>
    </div>

    <div class="card prod-card">
      <aside class="prod-cats">
        <div class="cats-head">商品分组</div>
        <button
          class="cat-item"
          :class="{ on: activeGroup === undefined }"
          type="button"
          @click="selectGroup(undefined)"
        >
          <span>全部商品</span>
          <em>{{ groups.reduce((sum, group) => sum + (group.productCount || 0), 0) }}</em>
        </button>
        <div v-for="group in groups" :key="group.id" class="cat-row">
          <button
            class="cat-item"
            :class="{ on: activeGroup === group.id }"
            type="button"
            @click="selectGroup(group.id)"
          >
            <span>{{ group.name }}</span>
            <em>{{ group.productCount }}</em>
          </button>
          <span class="cat-ops">
            <button class="cat-op" type="button" title="重命名分组" @click.stop="rename(group)">
              <el-icon><EditPen /></el-icon>
            </button>
            <button class="cat-op danger" type="button" title="删除分组" @click.stop="removeGroup(group)">
              <el-icon><Delete /></el-icon>
            </button>
          </span>
        </div>
        <div v-if="groups.length === 0" class="empty small">暂无分组</div>
      </aside>

      <section class="prod-main">
        <div class="prod-head">
          <h3>{{ groups.find((group) => group.id === activeGroup)?.name || '全部商品' }}（{{ total }}）</h3>
          <span class="hint">停用商品会立即从销售端消失</span>
        </div>

        <div class="filters">
          <div class="search">
            <el-icon class="search-icon"><Search /></el-icon>
            <input
              v-model="keyword"
              placeholder="搜索商品名称、品牌、型号"
              @keyup.enter="search"
            />
          </div>
          <select v-model="statusFilter" class="status-select" @change="search">
            <option value="">全部状态</option>
            <option value="ENABLED">启用</option>
            <option value="DISABLED">停用</option>
          </select>
          <button class="btn" type="button" @click="search">查询</button>
        </div>

        <div v-loading="loading" class="table-wrap">
          <table class="table prod-table">
            <thead>
              <tr>
                <th class="col-goods">名称</th>
                <th>品牌 / 型号</th>
                <th class="nowrap">分组</th>
                <th class="right nowrap">成本价</th>
                <th class="right nowrap">售价</th>
                <th class="right nowrap">渠道价</th>
                <th class="center">状态</th>
                <th class="center">排序</th>
                <th class="op-col">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="(row, index) in rows" :key="row.id">
                <td>
                  <div class="goods-cell">
                    <div class="thumb">
                      <img v-if="row.imageUrl" :src="row.imageUrl" alt="商品图片" />
                      <span v-else>无图</span>
                    </div>
                    <div class="goods-meta">
                      <strong>{{ row.name }}</strong>
                      <span class="meta-line">
                        <span
                          class="tag"
                          :class="{
                            orange: row.mode === 'YEARLY',
                            cyan: row.mode === 'BUYOUT',
                            gray: row.mode === 'ONE_TIME'
                          }"
                        >
                          {{ modeLabels[row.mode] || row.mode }}
                        </span>
                        <span v-if="row.tag" class="tag gray">{{ row.tag }}</span>
                      </span>
                      <span v-if="row.remark" class="remark">{{ row.remark }}</span>
                    </div>
                  </div>
                </td>
                <td>
                  <div class="brand-cell">
                    <strong>{{ row.brandCn || '—' }}</strong>
                    <span>{{ [row.brandEn, row.model].filter(Boolean).join(' · ') || '暂无品牌型号' }}</span>
                  </div>
                </td>
                <td class="nowrap">{{ row.groupName || '—' }}</td>
                <td class="right cost" title="成本价仅后台可见">¥{{ Number(row.cost || 0).toFixed(2) }}</td>
                <td class="right"><strong class="price">¥{{ Number(row.price).toFixed(2) }}</strong></td>
                <td class="right muted">
                  {{ row.channelPrice != null ? `¥${Number(row.channelPrice).toFixed(2)}` : '—' }}
                </td>
                <td class="center">
                  <label class="sw" :title="row.status === 'ENABLED' ? '点击下架' : '点击上架'">
                    <input
                      type="checkbox"
                      :checked="row.status === 'ENABLED'"
                      @change="toggleStatus(row)"
                    />
                    <span class="tr"></span>
                  </label>
                </td>
                <td class="center">
                  <span class="sort-no">{{ row.sort ?? (page - 1) * size + index + 1 }}</span>
                </td>
                <td class="op-cell">
                  <button class="btn mini" type="button" @click="openPrice(row)">快速改价</button>
                  <button class="btn mini ghost" type="button" @click="openEdit(row)">编辑</button>
                  <button class="btn mini danger" type="button" @click="removeProduct(row)">删除</button>
                </td>
              </tr>
              <tr v-if="!loading && rows.length === 0">
                <td colspan="9">
                  <div class="empty">该分组暂无商品，点击右上角「新增商品」添加</div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>

        <div class="pager">
          <el-pagination
            v-model:current-page="page"
            v-model:page-size="size"
            layout="total, prev, pager, next"
            :total="total"
            @current-change="loadProducts"
          />
        </div>
      </section>
    </div>

    <!-- 商品编辑 -->
    <div v-if="productVisible" class="modal-mask" @click.self="productVisible = false">
      <div class="modal-box editor-box">
        <div class="modal-head">
          <div>
            <h3>{{ productForm.id ? '编辑商品' : '新增商品' }}</h3>
            <div class="hint">成本价等内部字段仅在后台可见；保存后销售端报价立即同步。</div>
          </div>
          <button class="btn ghost mini" type="button" @click="productVisible = false">关闭</button>
        </div>

        <el-form
          ref="productFormRef"
          :model="productForm"
          :rules="productRules"
          label-position="top"
          class="prod-form"
        >
          <div class="sec-title">基础信息</div>
          <div class="form-grid">
            <el-form-item label="商品分组" prop="groupId">
              <select v-model.number="productForm.groupId">
                <option v-for="group in groups" :key="group.id" :value="group.id">
                  {{ group.name }}
                </option>
              </select>
            </el-form-item>
            <el-form-item label="商品名称" prop="name">
              <input v-model="productForm.name" maxlength="100" placeholder="如：收银一体机" />
            </el-form-item>
            <el-form-item label="中文品牌">
              <input v-model="productForm.brandCn" maxlength="50" placeholder="如：安付" />
            </el-form-item>
            <el-form-item label="英文品牌">
              <input v-model="productForm.brandEn" maxlength="50" placeholder="如：AnFu" />
            </el-form-item>
            <el-form-item label="型号">
              <input v-model="productForm.model" maxlength="100" placeholder="如：A8" />
            </el-form-item>
            <el-form-item label="标签">
              <input v-model="productForm.tag" maxlength="50" placeholder="如：热销" />
            </el-form-item>
            <el-form-item label="计费模式">
              <select v-model="productForm.mode">
                <option value="ONE_TIME">一次性</option>
                <option value="YEARLY">年费制</option>
                <option value="BUYOUT">买断制</option>
              </select>
            </el-form-item>
            <el-form-item label="单位">
              <input v-model="productForm.unit" maxlength="10" placeholder="件/年/套" />
            </el-form-item>
            <el-form-item label="售卖状态">
              <select v-model="productForm.status">
                <option value="ENABLED">启用</option>
                <option value="DISABLED">停用</option>
              </select>
            </el-form-item>
          </div>

          <div class="sec-title">价格信息</div>
          <div class="form-grid price-grid">
            <el-form-item label="成本价（内部可见）">
              <input v-model.number="productForm.cost" type="number" min="0" step="0.01" />
            </el-form-item>
            <el-form-item label="零售价" prop="price">
              <input v-model.number="productForm.price" type="number" min="0" step="0.01" />
            </el-form-item>
            <el-form-item label="渠道价">
              <input
                v-model.number="productForm.channelPrice"
                type="number"
                min="0"
                step="0.01"
                placeholder="可选"
              />
            </el-form-item>
          </div>

          <template v-if="productForm.mode !== 'ONE_TIME'">
            <div class="sec-title">
              <span>增值服务</span>
              <button class="btn ghost mini" type="button" @click="addVas">＋ 添加</button>
            </div>
            <div class="vas-list">
              <div v-for="(item, index) in productForm.vas" :key="index" class="vas-row">
                <input v-model="item.name" class="grow" placeholder="服务名称，如：安装调试" />
                <select v-model="item.payer" class="w-payer">
                  <option value="ME">付费给我</option>
                  <option value="CUSTOMER">客户自购</option>
                </select>
                <input v-model="item.billing" class="w-bill" placeholder="首次 / 每年" />
                <input
                  v-model.number="item.price"
                  class="w-price"
                  type="number"
                  min="0"
                  step="0.01"
                  placeholder="参考价"
                />
                <button class="btn mini danger" type="button" @click="productForm.vas.splice(index, 1)">
                  删除
                </button>
              </div>
              <div v-if="productForm.vas.length === 0" class="empty small">暂无增值服务</div>
            </div>
          </template>

          <div class="sec-title">
            <span>商品参数</span>
            <button class="btn ghost mini" type="button" @click="addSpec">＋ 添加参数</button>
          </div>
          <div class="spec-list">
            <div v-for="(item, index) in productForm.specs" :key="index" class="spec-row">
              <input v-model="item.name" class="w-name" placeholder="参数名，如：屏幕尺寸" />
              <input v-model="item.specValue" class="grow" placeholder="参数值，如：15.6 英寸" />
              <button class="btn mini danger" type="button" @click="productForm.specs.splice(index, 1)">
                删除
              </button>
            </div>
            <div v-if="productForm.specs.length === 0" class="empty small">暂无商品参数</div>
          </div>

          <div class="sec-title">图片与备注</div>
          <div class="img-row">
            <div class="fi">
              <label>图片地址</label>
              <input v-model="productForm.imageUrl" maxlength="500" placeholder="图片 URL（可选）" />
            </div>
            <div class="img-prev">
              <img v-if="productForm.imageUrl" :src="productForm.imageUrl" alt="商品图片" />
              <span v-else>未上传</span>
            </div>
          </div>
          <div class="fi remark-field">
            <label>备注</label>
            <textarea v-model="productForm.remark" rows="2" maxlength="500" placeholder="如：按年续费"></textarea>
          </div>
        </el-form>

        <div class="actions">
          <button class="btn ghost" type="button" @click="productVisible = false">取消</button>
          <button class="btn" type="button" :disabled="submitting" @click="submitProduct">
            {{ submitting ? '保存中…' : '保存商品' }}
          </button>
        </div>
      </div>
    </div>

    <!-- 快速改价 -->
    <div v-if="priceVisible" class="modal-mask" @click.self="priceVisible = false">
      <div class="modal-box price-box">
        <h3>快速改价</h3>
        <div class="price-sub">{{ priceForm.name }}</div>
        <div class="fi">
          <label>成本价（元，仅自己可见）</label>
          <input v-model.number="priceForm.cost" type="number" min="0" step="0.01" />
        </div>
        <div class="fi">
          <label>零售价（元）</label>
          <input v-model.number="priceForm.price" type="number" min="0" step="0.01" />
        </div>
        <div class="actions">
          <button class="btn ghost" type="button" @click="priceVisible = false">取消</button>
          <button class="btn" type="button" :disabled="priceSubmitting" @click="submitPrice">
            {{ priceSubmitting ? '保存中…' : '保存' }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.products-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.prod-toolbar {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 10px;
}

.prod-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.prod-actions .btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.prod-card {
  display: flex;
  align-items: stretch;
  padding: 0;
  overflow: hidden;
}

.prod-cats {
  width: 200px;
  flex: 0 0 200px;
  border-right: 1px solid var(--line);
  padding: 16px;
  display: flex;
  flex-direction: column;
  gap: 8px;
  background: #fbf7f3;
}

.cats-head {
  font-size: 11px;
  font-weight: 700;
  color: var(--ink3);
  letter-spacing: 0.5px;
}

.cat-row {
  position: relative;
}

.cat-item {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 10px 12px;
  border: 1px solid var(--line);
  border-radius: 10px;
  background: #fff;
  color: var(--ink2);
  font-size: 13px;
  font-family: inherit;
  text-align: left;
  cursor: pointer;
  transition: background 0.15s, border-color 0.15s;
}

.cat-item:hover {
  background: #fff7ef;
}

.cat-item.on {
  background: var(--brand);
  border-color: var(--brand);
  color: #fff;
  font-weight: 700;
}

.cat-item em {
  font-style: normal;
  font-size: 11px;
  opacity: 0.8;
}

.cat-ops {
  position: absolute;
  right: 8px;
  top: 50%;
  transform: translateY(-50%);
  display: none;
  align-items: center;
  gap: 4px;
  padding: 2px;
  background: rgba(255, 255, 255, 0.94);
  border-radius: 8px;
}

.cat-row:hover .cat-ops {
  display: flex;
}

.cat-op {
  width: 22px;
  height: 22px;
  padding: 0;
  border: 1px solid var(--line);
  border-radius: 6px;
  background: #fff;
  color: var(--ink2);
  font-size: 12px;
  line-height: 1;
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.cat-op:hover {
  border-color: var(--brand);
  color: var(--brand);
}

.cat-op.danger:hover {
  border-color: #fecaca;
  color: var(--danger);
  background: #fef2f2;
}

.prod-main {
  flex: 1;
  min-width: 0;
  padding: 18px 20px;
}

.prod-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 6px;
}

.prod-head h3 {
  margin: 0;
}

.prod-head .hint {
  margin: 0;
}

.filters {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.search {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 320px;
  max-width: 100%;
  margin: 0;
  padding: 0 12px;
  border: 1px solid var(--line);
  border-radius: 10px;
  background: #fff;
}

.search:focus-within {
  border-color: var(--brand);
}

.search-icon {
  color: var(--ink3);
  flex-shrink: 0;
}

.search input {
  flex: 1;
  min-width: 0;
  max-width: none;
  padding: 9px 0;
  border: none;
  outline: none;
  font-size: 13px;
  font-family: inherit;
  background: transparent;
  color: var(--ink);
}

.status-select {
  padding: 9px 12px;
  border: 1px solid var(--line);
  border-radius: 10px;
  font-size: 13px;
  font-family: inherit;
  background: #fff;
  color: var(--ink);
}

.status-select:focus {
  outline: none;
  border-color: var(--brand);
}

.table-wrap {
  min-height: 120px;
  overflow-x: auto;
}

.prod-table {
  width: 100%;
}

.prod-table th {
  white-space: nowrap;
}

.col-goods {
  min-width: 230px;
}

.right {
  text-align: right;
}

.center {
  text-align: center;
}

.nowrap {
  white-space: nowrap;
}

.goods-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.thumb {
  width: 44px;
  height: 44px;
  flex: 0 0 44px;
  display: flex;
  align-items: center;
  justify-content: center;
  border: 1px dashed var(--line);
  border-radius: 8px;
  background: #fbf7f3;
  overflow: hidden;
  font-size: 10px;
  color: var(--ink3);
}

.thumb img {
  width: 100%;
  height: 100%;
  object-fit: contain;
}

.goods-meta {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.goods-meta strong {
  font-size: 13px;
}

.meta-line {
  display: flex;
  align-items: center;
  gap: 4px;
  flex-wrap: wrap;
}

.goods-meta .remark {
  max-width: 230px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 11px;
  color: var(--ink3);
}

.brand-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.brand-cell strong {
  font-size: 13px;
}

.brand-cell span {
  font-size: 11px;
  color: var(--ink3);
}

.cost {
  color: var(--ink2);
  white-space: nowrap;
}

.price {
  color: var(--brand);
  white-space: nowrap;
}

.muted {
  color: var(--ink3);
}

.sort-no {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 24px;
  padding: 2px 6px;
  border-radius: 8px;
  background: #f7f6f4;
  font-size: 11px;
  color: var(--ink3);
}

.op-col {
  width: 215px;
}

.op-cell {
  white-space: nowrap;
}

.op-cell .btn + .btn {
  margin-left: 6px;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.empty.small {
  padding: 14px 0;
}

/* 弹窗 */
.modal-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 16px;
}

.modal-head h3 {
  margin: 0 0 4px;
}

.modal-head .hint {
  margin: 0;
  font-size: 11px;
  color: var(--ink3);
}

.editor-box {
  width: 760px;
  max-width: 94vw;
  padding: 22px 24px;
}

.price-box {
  width: 420px;
  max-width: 92vw;
}

.price-box h3 {
  margin: 0 0 4px;
}

.price-sub {
  margin-bottom: 14px;
  font-size: 13px;
  color: var(--ink2);
}

.sec-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin: 18px 0 10px;
  font-size: 11px;
  font-weight: 700;
  color: var(--ink3);
  letter-spacing: 0.5px;
}

.prod-form > .sec-title:first-child {
  margin-top: 0;
}

.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px 16px;
}

.form-grid.price-grid {
  grid-template-columns: repeat(3, 1fr);
}

.prod-form :deep(.el-form-item) {
  margin-bottom: 0;
}

.prod-form :deep(.el-form-item__content) {
  width: 100%;
}

.prod-form :deep(.el-form-item__label) {
  padding: 0 0 4px;
  font-size: 11px;
  font-weight: 600;
  color: var(--ink3);
  line-height: 1.4;
}

.prod-form input:not([type='checkbox']),
.prod-form select,
.prod-form textarea {
  width: 100%;
  padding: 9px 12px;
  border: 1px solid var(--line);
  border-radius: 10px;
  font-size: 13px;
  font-family: inherit;
  background: #fbf7f3;
  color: var(--ink);
}

.prod-form input:focus,
.prod-form select:focus,
.prod-form textarea:focus {
  outline: none;
  border-color: var(--brand);
}

.vas-list,
.spec-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.vas-row,
.spec-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: nowrap;
}

.vas-row .grow,
.spec-row .grow {
  flex: 1;
  min-width: 0;
  width: auto;
}

.vas-row .w-payer {
  width: 100px;
  flex: 0 0 100px;
}

.vas-row .w-bill {
  width: 92px;
  flex: 0 0 92px;
}

.vas-row .w-price {
  width: 96px;
  flex: 0 0 96px;
}

.spec-row .w-name {
  width: 180px;
  flex: 0 0 180px;
}

.vas-row .btn,
.spec-row .btn {
  flex: 0 0 auto;
}

.img-row {
  display: flex;
  align-items: flex-start;
  gap: 14px;
}

.img-row .fi {
  flex: 1;
  margin-bottom: 0;
}

.img-prev {
  width: 84px;
  height: 84px;
  flex: 0 0 84px;
  display: flex;
  align-items: center;
  justify-content: center;
  border: 1px dashed var(--line);
  border-radius: 10px;
  background: #fbf7f3;
  overflow: hidden;
  font-size: 11px;
  color: var(--ink3);
  margin-top: 20px;
}

.img-prev img {
  width: 100%;
  height: 100%;
  object-fit: contain;
}

.remark-field {
  margin-top: 12px;
}

.actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 18px;
}

@media (max-width: 900px) {
  .prod-card {
    flex-direction: column;
  }

  .prod-cats {
    width: 100%;
    flex: 1 1 auto;
    border-right: none;
    border-bottom: 1px solid var(--line);
  }

  .form-grid,
  .form-grid.price-grid {
    grid-template-columns: 1fr;
  }

  .vas-row,
  .spec-row {
    flex-wrap: wrap;
  }
}
</style>
