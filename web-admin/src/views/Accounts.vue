<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import {
  approveUser,
  createAdmin,
  deleteUser,
  fetchUserStats,
  fetchUsers,
  fetchWeComStatus,
  freezeUser,
  rejectUser,
  sendWeComTestMessage,
  syncWeComContacts,
  unfreezeUser,
  updateUser
} from '@/api/admin'
import { errorMessage } from '@/api/http'
import type { UserStats, UserView, WeComStatus } from '@/types/api'

type TabKey = 'pending' | 'sales' | 'frozen' | 'admins'

const route = useRoute()
const validTabs: TabKey[] = ['pending', 'sales', 'frozen', 'admins']
const initialTab = validTabs.includes(route.query.tab as TabKey) ? (route.query.tab as TabKey) : 'pending'

const activeTab = ref<TabKey>(initialTab)
const keyword = ref('')
const loading = ref(false)
const rows = ref<UserView[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const stats = ref<UserStats>({ pending: 0, sales: 0, frozen: 0, admins: 0 })
const wecomStatus = ref<WeComStatus | null>(null)
const syncing = ref(false)
const testingWecom = ref<number | null>(null)

const tabItems = computed(() => [
  { key: 'pending' as TabKey, label: '待审核', count: stats.value.pending },
  { key: 'sales' as TabKey, label: '业务员', count: stats.value.sales },
  { key: 'frozen' as TabKey, label: '冻结账号', count: stats.value.frozen },
  { key: 'admins' as TabKey, label: '管理员', count: stats.value.admins }
])

async function loadStats() {
  try {
    stats.value = await fetchUserStats()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

async function loadUsers() {
  loading.value = true
  try {
    const result = await fetchUsers({
      tab: activeTab.value,
      keyword: keyword.value.trim() || undefined,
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
  await Promise.all([loadStats(), loadUsers()])
}

async function loadWeComStatus() {
  try {
    wecomStatus.value = await fetchWeComStatus()
  } catch {
    wecomStatus.value = null
  }
}

async function handleSyncWeCom() {
  syncing.value = true
  try {
    const result = await syncWeComContacts()
    ElMessage.success(result.message)
    await refresh()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    syncing.value = false
  }
}

async function handleWeComTest(row: UserView) {
  if (!row.wecomUserid) return
  testingWecom.value = row.id
  try {
    const message = await sendWeComTestMessage(row.wecomUserid)
    ElMessage.success(message)
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    testingWecom.value = null
  }
}

function search() {
  page.value = 1
  loadUsers()
}

watch(activeTab, () => {
  page.value = 1
  loadUsers()
})

onMounted(() => {
  refresh()
  loadWeComStatus()
})

function statusLabel(status: string) {
  return status === 'ACTIVE' ? '正常' : status === 'PENDING' ? '待审核' : '已冻结'
}

function statusType(status: string) {
  return status === 'ACTIVE' ? 'success' : status === 'PENDING' ? 'warning' : 'danger'
}

function formatTime(value?: string) {
  return value ? new Date(value).toLocaleString('zh-CN', { hour12: false }) : '-'
}

async function runAction(message: string, action: () => Promise<void>, successText: string, type: 'warning' | 'error' = 'warning') {
  try {
    await ElMessageBox.confirm(message, '操作确认', {
      confirmButtonText: '确认',
      cancelButtonText: '取消',
      type
    })
  } catch {
    return
  }
  try {
    await action()
    ElMessage.success(successText)
    await refresh()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

function handleApprove(row: UserView) {
  runAction(`确认通过「${row.name}」的注册申请？`, () => approveUser(row.id), '已通过审核')
}

function handleReject(row: UserView) {
  runAction(`拒绝后将删除「${row.name}」的注册申请，该手机号可重新注册。`, () => rejectUser(row.id), '已拒绝', 'error')
}

function handleFreeze(row: UserView) {
  const transferTip = row.role === 'SALES' ? '，其客户和已认领线索会转交默认管理员' : ''
  runAction(
    `冻结后「${row.name}」将立即无法登录${transferTip}，确定继续？`,
    () => freezeUser(row.id),
    row.role === 'SALES' ? '账号已冻结，业务数据已转交管理员' : '账号已冻结'
  )
}

function handleUnfreeze(row: UserView) {
  runAction(`确认解冻「${row.name}」的账号？`, () => unfreezeUser(row.id), '账号已解冻')
}

function handleDelete(row: UserView) {
  runAction(
    `删除后账号不可恢复，且该账号名下不能存在业务数据。确定删除「${row.name}」？`,
    () => deleteUser(row.id),
    '账号已删除',
    'error'
  )
}

const createVisible = ref(false)
const createFormRef = ref<FormInstance>()
const createForm = reactive({ name: '', phone: '', password: '' })
const createRules: FormRules = {
  name: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  phone: [
    { required: true, message: '请输入管理员账号', trigger: 'blur' },
    { pattern: /^[A-Za-z0-9_]{3,32}$/, message: '账号需为 3-32 位字母、数字或下划线', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入初始密码', trigger: 'blur' },
    { min: 6, max: 32, message: '密码长度需为 6-32 位', trigger: 'blur' }
  ]
}

function openCreate() {
  createForm.name = ''
  createForm.phone = ''
  createForm.password = ''
  createVisible.value = true
}

async function submitCreate() {
  if (!createFormRef.value) return
  const valid = await createFormRef.value.validate().catch(() => false)
  if (!valid) return
  try {
    await createAdmin({ ...createForm })
    ElMessage.success('管理员已创建')
    createVisible.value = false
    await refresh()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

const editVisible = ref(false)
const editFormRef = ref<FormInstance>()
const editForm = reactive({ id: 0, name: '', phone: '', password: '', wecomUserid: '' })
const editRules: FormRules = {
  name: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  phone: [
    { required: true, message: '请输入账号', trigger: 'blur' },
    { pattern: /^[A-Za-z0-9_]{3,32}$/, message: '账号需为 3-32 位字母、数字或下划线', trigger: 'blur' }
  ],
  password: [{ min: 6, max: 32, message: '密码长度需为 6-32 位', trigger: 'blur' }],
  wecomUserid: [{ pattern: /^$|^[A-Za-z0-9_-]{1,64}$/, message: '企微 UserID 格式不正确', trigger: 'blur' }]
}

function openEdit(row: UserView) {
  editForm.id = row.id
  editForm.name = row.name
  editForm.phone = row.phone
  editForm.password = ''
  editForm.wecomUserid = row.wecomUserid || ''
  editVisible.value = true
}

async function submitEdit() {
  if (!editFormRef.value) return
  const valid = await editFormRef.value.validate().catch(() => false)
  if (!valid) return
  try {
    await updateUser(editForm.id, {
      name: editForm.name,
      phone: editForm.phone,
      password: editForm.password || undefined,
      wecomUserid: editForm.wecomUserid.trim()
    })
    ElMessage.success('账号资料已更新')
    editVisible.value = false
    await refresh()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}
</script>

<template>
  <div class="accounts">
    <div class="toolbar">
      <div>
        <h2 class="page-title">账号资料</h2>
        <p class="page-sub">审核注册申请、维护业务员与管理员账号，冻结立即生效。</p>
      </div>
      <div class="toolbar-actions">
        <button
          v-if="wecomStatus?.enabled"
          class="btn ghost"
          type="button"
          :disabled="syncing"
          @click="handleSyncWeCom"
        >
          {{ syncing ? '同步中…' : '同步企业微信通讯录' }}
        </button>
        <button class="btn ghost" type="button" @click="refresh">刷新</button>
      </div>
    </div>

    <div class="filter-bar">
      <div class="search">
        <input v-model="keyword" placeholder="🔍 搜索姓名、账号或真实姓名" @keyup.enter="search" />
      </div>
      <button class="btn" type="button" @click="search">查询</button>
      <button v-if="keyword" class="btn ghost mini" type="button" @click="keyword = ''; search()">清空</button>
      <span class="filter-tip">当前分类共 {{ total }} 条</span>
    </div>

    <div v-loading="loading" class="card-list">
      <section class="card account-card">
        <div class="card-head">
          <h3>待审核（{{ stats.pending }}）</h3>
          <button
            v-if="activeTab !== 'pending'"
            class="btn ghost mini"
            type="button"
            @click="activeTab = 'pending'"
          >
            查看
          </button>
        </div>
        <table class="table">
          <thead>
            <tr>
              <th>姓名</th>
              <th>手机号（登录账号）</th>
              <th>注册时间</th>
              <th class="col-status">状态</th>
              <th class="col-ops">操作</th>
            </tr>
          </thead>
          <tbody v-if="activeTab === 'pending'">
            <tr v-for="row in rows" :key="row.id">
              <td><b>{{ row.name }}</b></td>
              <td>{{ row.phone }}</td>
              <td>{{ formatTime(row.createdAt) }}</td>
              <td><span class="tag orange">{{ statusLabel(row.status) }}</span></td>
              <td class="ops">
                <button class="btn mini" type="button" @click="handleApprove(row)">✓ 通过</button>
                <button class="btn mini danger" type="button" @click="handleReject(row)">✗ 拒绝</button>
              </td>
            </tr>
            <tr v-if="!loading && rows.length === 0">
              <td colspan="5"><div class="empty">暂无待审核账号</div></td>
            </tr>
          </tbody>
          <tbody v-else>
            <tr>
              <td colspan="5"><div class="empty">共 {{ stats.pending }} 个待审核账号，点击「查看」开始审核</div></td>
            </tr>
          </tbody>
        </table>
      </section>

      <section class="card account-card">
        <div class="card-head">
          <h3>业务员账号</h3>
          <button
            v-if="activeTab !== 'sales'"
            class="btn ghost mini"
            type="button"
            @click="activeTab = 'sales'"
          >
            查看
          </button>
        </div>
        <table class="table">
          <thead>
            <tr>
              <th>姓名</th>
              <th>手机号</th>
              <th>角色</th>
              <th>来源</th>
              <th>实名</th>
              <th class="col-status">状态</th>
              <th class="col-ops wide">操作</th>
            </tr>
          </thead>
          <tbody v-if="activeTab === 'sales'">
            <tr v-for="row in rows" :key="row.id">
              <td><b>{{ row.name }}</b></td>
              <td>{{ row.phone }}</td>
              <td>
                <span v-if="row.role === 'ADMIN'" class="tag blue">管理员</span>
                <span v-else>业务员</span>
              </td>
              <td>
                <span class="tag" :class="row.source === 'WECOM' ? 'blue' : 'gray'">
                  {{ row.source === 'WECOM' ? '企业微信' : '本地' }}
                </span>
              </td>
              <td>
                <span class="tag" :class="row.idVerified ? 'green' : 'gray'">
                  {{ row.idVerified ? '已实名' : '未实名' }}
                </span>
              </td>
              <td>
                <span
                  class="tag"
                  :class="row.status === 'ACTIVE' ? 'green' : row.status === 'PENDING' ? 'orange' : 'gray'"
                >
                  {{ statusLabel(row.status) }}
                </span>
              </td>
              <td class="ops">
                <button class="btn mini ghost" type="button" @click="openEdit(row)">编辑</button>
                <button
                  v-if="row.wecomUserid"
                  class="btn mini ghost"
                  type="button"
                  :disabled="testingWecom === row.id"
                  @click="handleWeComTest(row)"
                >
                  {{ testingWecom === row.id ? '发送中…' : '企微测试' }}
                </button>
                <button class="btn mini danger" type="button" @click="handleFreeze(row)">冻结</button>
                <button class="btn mini danger" type="button" @click="handleDelete(row)">删除</button>
              </td>
            </tr>
            <tr v-if="!loading && rows.length === 0">
              <td colspan="7"><div class="empty">暂无业务员账号</div></td>
            </tr>
          </tbody>
          <tbody v-else>
            <tr>
              <td colspan="7"><div class="empty">共 {{ stats.sales }} 个业务员账号，点击「查看」展开列表</div></td>
            </tr>
          </tbody>
        </table>
      </section>

      <section class="card account-card">
        <div class="card-head">
          <h3>冻结账号</h3>
          <button
            v-if="activeTab !== 'frozen'"
            class="btn ghost mini"
            type="button"
            @click="activeTab = 'frozen'"
          >
            查看
          </button>
        </div>
        <table class="table">
          <thead>
            <tr>
              <th>姓名</th>
              <th>手机号</th>
              <th class="col-status">状态</th>
              <th class="col-ops">操作</th>
            </tr>
          </thead>
          <tbody v-if="activeTab === 'frozen'">
            <tr v-for="row in rows" :key="row.id">
              <td><b>{{ row.name }}</b></td>
              <td>{{ row.phone }}</td>
              <td><span class="tag gray">{{ statusLabel(row.status) }}</span></td>
              <td class="ops">
                <button class="btn mini" type="button" @click="handleUnfreeze(row)">解冻</button>
                <button class="btn mini danger" type="button" @click="handleDelete(row)">删除</button>
              </td>
            </tr>
            <tr v-if="!loading && rows.length === 0">
              <td colspan="4"><div class="empty">暂无冻结账号</div></td>
            </tr>
          </tbody>
          <tbody v-else>
            <tr>
              <td colspan="4"><div class="empty">共 {{ stats.frozen }} 个冻结账号，点击「查看」展开列表</div></td>
            </tr>
          </tbody>
        </table>
      </section>

      <section class="card account-card">
        <div class="card-head">
          <h3>后台管理员</h3>
          <div class="head-actions">
            <button
              v-if="activeTab !== 'admins'"
              class="btn ghost mini"
              type="button"
              @click="activeTab = 'admins'"
            >
              查看
            </button>
            <button class="btn mini" type="button" @click="openCreate">＋ 新增管理员</button>
          </div>
        </div>
        <div class="hint">新增管理员拥有同等后台权限，请妥善保管初始密码；编辑资料时可重置密码。</div>
        <table class="table">
          <thead>
            <tr>
              <th>姓名</th>
              <th>登录账号</th>
              <th>注册时间</th>
              <th class="col-ops wide">操作</th>
            </tr>
          </thead>
          <tbody v-if="activeTab === 'admins'">
            <tr v-for="row in rows" :key="row.id">
              <td><b>{{ row.name }}</b></td>
              <td>{{ row.phone }}</td>
              <td>{{ formatTime(row.createdAt) }}</td>
              <td class="ops">
                <button class="btn mini ghost" type="button" @click="openEdit(row)">编辑</button>
                <button class="btn mini danger" type="button" @click="handleFreeze(row)">冻结</button>
                <button class="btn mini danger" type="button" @click="handleDelete(row)">删除</button>
              </td>
            </tr>
            <tr v-if="!loading && rows.length === 0">
              <td colspan="4"><div class="empty">暂无管理员账号</div></td>
            </tr>
          </tbody>
          <tbody v-else>
            <tr>
              <td colspan="4"><div class="empty">共 {{ stats.admins }} 个管理员账号，点击「查看」展开列表</div></td>
            </tr>
          </tbody>
        </table>
      </section>
    </div>

    <div class="pager">
      <el-pagination
        v-model:current-page="page"
        v-model:page-size="size"
        layout="total, prev, pager, next"
        :total="total"
        @current-change="loadUsers"
      />
    </div>

    <div v-if="createVisible" class="modal-mask" @click.self="createVisible = false">
      <div class="modal-box wide">
        <h3>新增后台管理员</h3>
        <p class="modal-sub">新增管理员拥有同等后台权限，请妥善保管初始密码。</p>
        <el-form ref="createFormRef" :model="createForm" :rules="createRules" class="modal-form">
          <div class="fi">
            <label>姓名</label>
            <el-form-item prop="name">
              <el-input v-model="createForm.name" placeholder="请输入姓名" maxlength="20" />
            </el-form-item>
          </div>
          <div class="fi">
            <label>管理员账号</label>
            <el-form-item prop="phone">
              <el-input v-model="createForm.phone" placeholder="3-32 位字母、数字或下划线" maxlength="32" />
            </el-form-item>
          </div>
          <div class="fi">
            <label>初始密码</label>
            <el-form-item prop="password">
              <el-input v-model="createForm.password" type="password" show-password placeholder="至少 6 位" maxlength="32" />
            </el-form-item>
          </div>
          <div class="actions">
            <button class="btn ghost" type="button" @click="createVisible = false">取消</button>
            <button class="btn" type="button" @click="submitCreate">创建管理员</button>
          </div>
        </el-form>
      </div>
    </div>

    <div v-if="editVisible" class="modal-mask" @click.self="editVisible = false">
      <div class="modal-box">
        <h3>编辑账号资料</h3>
        <p class="modal-sub">修改姓名或登录账号；如需重置密码，填写新密码即可。</p>
        <el-form ref="editFormRef" :model="editForm" :rules="editRules" class="modal-form">
          <div class="fi">
            <label>姓名</label>
            <el-form-item prop="name">
              <el-input v-model="editForm.name" maxlength="20" />
            </el-form-item>
          </div>
          <div class="fi">
            <label>账号</label>
            <el-form-item prop="phone">
              <el-input v-model="editForm.phone" maxlength="32" />
            </el-form-item>
          </div>
          <div class="fi">
            <label>企业微信 UserID（选填）</label>
            <el-form-item prop="wecomUserid">
              <el-input v-model="editForm.wecomUserid" placeholder="绑定后可企微免登录；留空解除绑定" maxlength="64" />
            </el-form-item>
          </div>
          <div class="fi">
            <label>重置密码（选填）</label>
            <el-form-item prop="password">
              <el-input v-model="editForm.password" type="password" show-password placeholder="留空表示不修改" maxlength="32" />
            </el-form-item>
          </div>
          <div class="actions">
            <button class="btn ghost" type="button" @click="editVisible = false">取消</button>
            <button class="btn" type="button" @click="submitEdit">保存</button>
          </div>
        </el-form>
      </div>
    </div>
  </div>
</template>

<style scoped>
.accounts {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.toolbar-actions {
  display: flex;
  gap: 10px;
}

.filter-bar {
  display: flex;
  align-items: center;
  gap: 10px;
}

.filter-bar .search {
  flex: 1;
  max-width: 420px;
  margin: 0;
}

.filter-tip {
  margin-left: auto;
  font-size: 12px;
  color: var(--ink3);
}

.card-list {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.card-list .card {
  margin-bottom: 0;
}

.account-card {
  padding: 18px;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}

.card-head h3 {
  margin: 0;
}

.head-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.account-card .hint {
  margin: 0 0 12px;
}

.table {
  width: 100%;
}

.col-status {
  width: 100px;
}

.col-ops {
  width: 180px;
}

.col-ops.wide {
  width: 240px;
}

.ops {
  white-space: nowrap;
}

.ops .btn + .btn {
  margin-left: 8px;
}

.pager {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  background: #fff;
  border-radius: 12px;
  padding: 10px 16px;
  box-shadow: 0 2px 10px rgba(43, 33, 24, 0.07);
}

.modal-box.wide {
  width: 440px;
}

.modal-sub {
  margin: -4px 0 16px;
  font-size: 12px;
  color: var(--ink3);
}

.modal-form :deep(.el-form-item) {
  margin-bottom: 0;
}

.modal-form :deep(.el-form-item__content) {
  display: block;
  line-height: normal;
}

.modal-form :deep(.el-form-item__error) {
  position: static;
  padding-top: 4px;
}

.modal-form :deep(.el-input__wrapper) {
  background: #fbf7f3;
  box-shadow: 0 0 0 1px var(--line) inset;
  border-radius: 10px;
  padding: 2px 12px;
}

.modal-form :deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 1px var(--brand) inset;
}

.modal-form :deep(.el-input__inner) {
  height: 36px;
  padding: 0;
  border: none;
  border-radius: 0;
  background: transparent;
  color: var(--ink);
}

.modal-box .actions .btn {
  flex: 1;
}

@media (max-width: 900px) {
  .filter-tip {
    display: none;
  }
}
</style>
