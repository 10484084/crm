<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Download, Plus, Refresh } from '@element-plus/icons-vue'
import { fetchSalesOptions } from '@/api/admin'
import { downloadLeadTemplate } from '@/api/business'
import {
  createNavigationGroup,
  createNavigationLink,
  deleteNavigationGroup,
  deleteNavigationLink,
  fetchNavigation,
  fetchSettings,
  saveCompany,
  savePush,
  testPush,
  updateNavigationGroup,
  updateNavigationLink
} from '@/api/settings'
import { errorMessage } from '@/api/http'
import type { CompanySettings, NavigationGroup, NavigationLink, PushSettings, UserView } from '@/types/api'

const loading = ref(false)
const company = ref<CompanySettings>({ name: '', phone: '', address: '' })
const push = ref<PushSettings>({ webhook: '', pushTime: '08:30', enabled: false, personal: false, scope: 'ALL', ownerIds: [] })
const sales = ref<UserView[]>([])
const groups = ref<NavigationGroup[]>([])
const savingCompany = ref(false)
const savingPush = ref(false)
const testingPush = ref(false)

async function load() {
  loading.value = true
  try {
    const [settings, navigation, owners] = await Promise.all([fetchSettings(), fetchNavigation(), fetchSalesOptions()])
    company.value = settings.company
    push.value = { ...settings.push, ownerIds: settings.push.ownerIds || [] }
    groups.value = navigation
    sales.value = owners
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    loading.value = false
  }
}

async function submitCompany() {
  if (!company.value.name.trim() || !company.value.phone.trim()) {
    ElMessage.warning('公司名称和联系电话不能为空')
    return
  }
  savingCompany.value = true
  try {
    company.value = await saveCompany(company.value)
    ElMessage.success('公司信息已保存，报价与合同将使用新信息')
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    savingCompany.value = false
  }
}

async function submitPush() {
  savingPush.value = true
  try {
    push.value = await savePush({
      webhook: push.value.webhook.trim(), pushTime: push.value.pushTime,
      enabled: push.value.enabled, personal: push.value.personal,
      scope: push.value.scope, ownerIds: push.value.ownerIds
    })
    ElMessage.success('待办推送配置已保存')
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    savingPush.value = false
  }
}

async function handleTestPush() {
  testingPush.value = true
  try {
    const result = await testPush()
    push.value.lastResult = result
    if (result.success) ElMessage.success('测试消息发送成功')
    else ElMessage.error(result.message)
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    testingPush.value = false
  }
}

function formatTime(value?: string) {
  return value ? new Date(value).toLocaleString('zh-CN', { hour12: false }) : '-'
}

async function downloadTemplate() {
  try {
    const blob = await downloadLeadTemplate()
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = '线索导入模板.xlsx'
    link.click()
    URL.revokeObjectURL(url)
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

const groupVisible = ref(false)
const groupSaving = ref(false)
const groupForm = ref({ id: 0, name: '', sort: 0 })

function openGroup(group?: NavigationGroup) {
  groupForm.value = group ? { id: group.id, name: group.name, sort: group.sort } : { id: 0, name: '', sort: groups.value.length }
  groupVisible.value = true
}

async function submitGroup() {
  if (!groupForm.value.name.trim()) {
    ElMessage.warning('请输入分组名称')
    return
  }
  groupSaving.value = true
  try {
    const payload = { name: groupForm.value.name.trim(), sort: groupForm.value.sort }
    if (groupForm.value.id) await updateNavigationGroup(groupForm.value.id, payload)
    else await createNavigationGroup(payload)
    groupVisible.value = false
    groups.value = await fetchNavigation()
    ElMessage.success('导航分组已保存')
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    groupSaving.value = false
  }
}

async function removeGroup(group: NavigationGroup) {
  try {
    await ElMessageBox.confirm(`确认删除分组「${group.name}」？组内存在链接时将被拒绝。`, '删除分组', { type: 'warning' })
    await deleteNavigationGroup(group.id)
    groups.value = await fetchNavigation()
    ElMessage.success('分组已删除')
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(errorMessage(error))
  }
}

const linkVisible = ref(false)
const linkSaving = ref(false)
const linkForm = ref({ id: 0, groupId: 0, name: '', url: '', sort: 0, enabled: true })

function openLink(groupId: number, link?: NavigationLink) {
  linkForm.value = link ? { ...link } : { id: 0, groupId, name: '', url: 'https://', sort: 0, enabled: true }
  linkVisible.value = true
}

async function submitLink() {
  if (!linkForm.value.name.trim() || !/^https?:\/\/.+/.test(linkForm.value.url.trim())) {
    ElMessage.warning('请输入链接名称和以 http:// 或 https:// 开头的 URL')
    return
  }
  linkSaving.value = true
  try {
    const payload = {
      groupId: linkForm.value.groupId, name: linkForm.value.name.trim(), url: linkForm.value.url.trim(),
      sort: linkForm.value.sort, enabled: linkForm.value.enabled
    }
    if (linkForm.value.id) await updateNavigationLink(linkForm.value.id, payload)
    else await createNavigationLink(payload)
    linkVisible.value = false
    groups.value = await fetchNavigation()
    ElMessage.success('导航链接已保存')
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    linkSaving.value = false
  }
}

async function toggleLink(link: NavigationLink) {
  try {
    await updateNavigationLink(link.id, {
      groupId: link.groupId, name: link.name, url: link.url, sort: link.sort, enabled: link.enabled
    })
    ElMessage.success(link.enabled ? '链接已启用' : '链接已停用')
  } catch (error) {
    link.enabled = !link.enabled
    ElMessage.error(errorMessage(error))
  }
}

async function removeLink(link: NavigationLink) {
  try {
    await ElMessageBox.confirm(`确认删除链接「${link.name}」？`, '删除链接', { type: 'warning' })
    await deleteNavigationLink(link.id)
    groups.value = await fetchNavigation()
    ElMessage.success('链接已删除')
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(errorMessage(error))
  }
}

onMounted(load)
</script>

<template>
  <div v-loading="loading" class="settings-page">
    <div class="toolbar">
      <div>
        <h2 class="page-title">系统设置</h2>
        <p class="page-sub">配置保存后立即生效，关键修改自动写入操作日志。</p>
      </div>
      <button class="btn ghost mini" type="button" @click="load">
        <el-icon><Refresh /></el-icon>刷新
      </button>
    </div>

    <!-- 待办推送 -->
    <section class="card setting-card">
      <div class="card-head">
        <div class="card-title">
          <h3>待办推送</h3>
          <p class="hint">每日按业务员推送当日未完成待办，可发送到企业微信群和个人企微。</p>
        </div>
        <span class="tag" :class="push.enabled || push.personal ? 'green' : 'gray'">{{ push.enabled || push.personal ? '已启用' : '已停用' }}</span>
      </div>

      <div class="push-grid">
        <div class="push-form">
          <div class="fi">
            <label>企业微信群机器人 Webhook</label>
            <input v-model="push.webhook" placeholder="https://qyapi.weixin.qq.com/cgi-bin/webhook/send?key=..." />
          </div>

          <div class="form-row">
            <div class="fi">
              <label>每日推送时间</label>
              <input v-model="push.pushTime" type="time" step="1800" />
            </div>
            <div class="fi">
              <label>启用状态</label>
              <label class="switch-line">
                <span class="sw">
                  <input v-model="push.enabled" type="checkbox" />
                  <span class="tr"></span>
                </span>
                <span class="switch-text">{{ push.enabled ? '启用' : '停用' }}</span>
              </label>
            </div>
          </div>

          <div class="form-row">
            <div class="fi">
              <label>推送范围</label>
              <select v-model="push.scope">
                <option value="ALL">全部在职业务员</option>
                <option value="SELECTED">指定业务员</option>
              </select>
            </div>
            <div v-if="push.scope === 'SELECTED'" class="fi">
              <label>指定业务员</label>
              <select v-model="push.ownerIds" class="multi-select" multiple>
                <option v-for="owner in sales" :key="owner.id" :value="owner.id">{{ owner.name }}</option>
              </select>
            </div>
          </div>
          <p v-if="push.scope === 'SELECTED'" class="field-hint">按住 Ctrl / ⌘ 可多选业务员</p>

          <div class="fi">
            <label>个人企微推送</label>
            <label class="switch-line">
              <span class="sw">
                <input v-model="push.personal" type="checkbox" />
                <span class="tr"></span>
              </span>
              <span class="switch-text">{{ push.personal ? '同时推送到个人企微' : '不推送个人企微' }}</span>
            </label>
            <p class="field-hint">仅推送给已绑定企微 UserID 且当日有待办的业务员。</p>
          </div>

          <div class="actions">
            <button class="btn" type="button" :disabled="savingPush" @click="submitPush">
              {{ savingPush ? '保存中…' : '保存推送配置' }}
            </button>
            <button class="btn ghost" type="button" :disabled="testingPush" @click="handleTestPush">
              {{ testingPush ? '发送中…' : '测试发送' }}
            </button>
          </div>
        </div>

        <aside class="push-status">
          <h4>最近一次推送结果</h4>
          <div v-if="!push.lastResult" class="empty">尚未发送过测试或定时推送</div>
          <template v-else>
            <div class="result" :class="push.lastResult.success ? 'ok' : 'bad'">
              <strong>{{ push.lastResult.success ? '发送成功' : '发送失败' }}</strong>
              <p>{{ push.lastResult.message }}</p>
            </div>
            <dl class="result-meta">
              <div><dt>时间</dt><dd>{{ formatTime(push.lastResult.pushedAt) }}</dd></div>
              <div><dt>覆盖业务员</dt><dd>{{ push.lastResult.recipientCount }} 人</dd></div>
            </dl>
          </template>
        </aside>
      </div>
    </section>

    <!-- 公司信息 -->
    <section class="card setting-card">
      <div class="card-head">
        <div class="card-title">
          <h3>公司信息</h3>
          <p class="hint">自动带入报价长图和合同正文的甲方信息。</p>
        </div>
        <span class="tag green">单据联动</span>
      </div>

      <div class="company-grid">
        <div class="company-form">
          <div class="fi">
            <label>公司名称</label>
            <input v-model="company.name" maxlength="100" placeholder="请输入公司全称" />
          </div>
          <div class="form-row">
            <div class="fi">
              <label>联系电话</label>
              <input v-model="company.phone" maxlength="30" placeholder="手机号或座机号" />
            </div>
            <div class="fi">
              <label>通讯地址</label>
              <input v-model="company.address" maxlength="255" placeholder="省 / 市 / 区 / 详细地址" />
            </div>
          </div>
          <div class="actions">
            <button class="btn" type="button" :disabled="savingCompany" @click="submitCompany">
              {{ savingCompany ? '保存中…' : '保存公司信息' }}
            </button>
          </div>
        </div>

        <aside class="doc-preview">
          <div class="preview-head">
            <span class="preview-logo">安</span>
            <div class="preview-name">
              <strong>{{ company.name || '公司名称预览' }}</strong>
              <span>报价单 / 合同甲方信息预览</span>
            </div>
          </div>
          <dl class="preview-meta">
            <div><dt>联系电话</dt><dd>{{ company.phone || '-' }}</dd></div>
            <div><dt>通讯地址</dt><dd>{{ company.address || '-' }}</dd></div>
          </dl>
          <p class="preview-foot">保存后将同步更新后续生成的报价与合同</p>
        </aside>
      </div>
    </section>

    <!-- 线索导入模板 -->
    <section class="card setting-card">
      <div class="card-head">
        <div class="card-title">
          <h3>线索导入模板</h3>
          <p class="hint">此处与公海线索导入页共用同一后端模板，字段不可自定义。</p>
        </div>
        <button class="btn" type="button" @click="downloadTemplate">
          <el-icon><Download /></el-icon>下载标准模板
        </button>
      </div>

      <table class="table field-table">
        <thead>
          <tr><th class="col-field">固定字段</th><th>填写与解析说明</th></tr>
        </thead>
        <tbody>
          <tr>
            <td><strong>统一社会信用代码</strong></td>
            <td>选填，用于现有线索、客户及文件内去重</td>
          </tr>
          <tr>
            <td><strong>字号名称</strong></td>
            <td>必填，自动清洗个体工商户等括注</td>
          </tr>
          <tr>
            <td><strong>经营场所</strong></td>
            <td>必填，自动拆分省市区与详细地址</td>
          </tr>
          <tr>
            <td><strong>经营者姓名</strong></td>
            <td>选填，缺失时尝试从字号名称提取</td>
          </tr>
        </tbody>
      </table>
      <p class="hint foot-hint">模板包含一行示例数据和“填写说明”工作表，支持 .xlsx / .xls / .csv，单次建议 5000 条以内。</p>
    </section>

    <!-- 网址导航 -->
    <section class="card setting-card">
      <div class="card-head">
        <div class="card-title">
          <h3>网址导航后台</h3>
          <p class="hint">维护独立导航应用的分组与链接，公开接口仅返回启用链接。</p>
        </div>
        <button class="btn" type="button" @click="openGroup()">
          <el-icon><Plus /></el-icon>新增分组
        </button>
      </div>

      <div v-if="groups.length === 0" class="empty">暂无导航分组</div>
      <div v-else class="nav-groups">
        <div v-for="group in groups" :key="group.id" class="nav-group">
          <div class="nav-group-head">
            <div class="group-name">
              <strong>{{ group.name }}</strong>
              <span>排序 {{ group.sort }} · {{ group.links.length }} 个链接</span>
            </div>
            <div class="nav-actions">
              <button class="btn ghost mini" type="button" @click="openGroup(group)">编辑分组</button>
              <button class="btn ghost mini" type="button" @click="openLink(group.id)">新增链接</button>
              <button class="btn danger mini" type="button" @click="removeGroup(group)">删除分组</button>
            </div>
          </div>

          <table v-if="group.links.length" class="table link-table">
            <thead>
              <tr>
                <th>链接名称</th>
                <th>URL</th>
                <th class="col-sort">排序</th>
                <th class="col-sw">启用</th>
                <th class="col-act">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="link in group.links" :key="link.id">
                <td>{{ link.name }}</td>
                <td class="url-cell">
                  <a :href="link.url" target="_blank" rel="noopener">{{ link.url }}</a>
                </td>
                <td>{{ link.sort }}</td>
                <td>
                  <label class="sw">
                    <input v-model="link.enabled" type="checkbox" @change="toggleLink(link)" />
                    <span class="tr"></span>
                  </label>
                </td>
                <td class="op-cell">
                  <button class="btn ghost mini" type="button" @click="openLink(group.id, link)">编辑</button>
                  <button class="btn danger mini" type="button" @click="removeLink(link)">删除</button>
                </td>
              </tr>
            </tbody>
          </table>
          <div v-else class="empty small">该分组暂无链接</div>
        </div>
      </div>
    </section>

    <!-- 分组弹窗 -->
    <div v-if="groupVisible" class="modal-mask" @click.self="groupVisible = false">
      <div class="modal-box">
        <h3>{{ groupForm.id ? '编辑导航分组' : '新增导航分组' }}</h3>
        <div class="fi">
          <label>分组名称</label>
          <input v-model="groupForm.name" maxlength="100" placeholder="如：常用系统" />
        </div>
        <div class="fi">
          <label>排序值</label>
          <input v-model.number="groupForm.sort" type="number" min="0" max="9999" />
        </div>
        <div class="actions">
          <button class="btn ghost" type="button" @click="groupVisible = false">取消</button>
          <button class="btn" type="button" :disabled="groupSaving" @click="submitGroup">
            {{ groupSaving ? '保存中…' : '保存' }}
          </button>
        </div>
      </div>
    </div>

    <!-- 链接弹窗 -->
    <div v-if="linkVisible" class="modal-mask" @click.self="linkVisible = false">
      <div class="modal-box wide">
        <h3>{{ linkForm.id ? '编辑导航链接' : '新增导航链接' }}</h3>
        <div class="fi">
          <label>所属分组</label>
          <select v-model="linkForm.groupId">
            <option v-for="group in groups" :key="group.id" :value="group.id">{{ group.name }}</option>
          </select>
        </div>
        <div class="form-row">
          <div class="fi">
            <label>链接名称</label>
            <input v-model="linkForm.name" maxlength="100" placeholder="请输入链接名称" />
          </div>
          <div class="fi">
            <label>排序值</label>
            <input v-model.number="linkForm.sort" type="number" min="0" max="9999" />
          </div>
        </div>
        <div class="fi">
          <label>URL</label>
          <input v-model="linkForm.url" maxlength="1000" placeholder="https://" />
        </div>
        <div class="fi">
          <label>启用状态</label>
          <label class="switch-line">
            <span class="sw">
              <input v-model="linkForm.enabled" type="checkbox" />
              <span class="tr"></span>
            </span>
            <span class="switch-text">{{ linkForm.enabled ? '启用' : '停用' }}</span>
          </label>
        </div>
        <div class="actions">
          <button class="btn ghost" type="button" @click="linkVisible = false">取消</button>
          <button class="btn" type="button" :disabled="linkSaving" @click="submitLink">
            {{ linkSaving ? '保存中…' : '保存' }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.settings-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-height: 300px;
}

.toolbar {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.toolbar .btn,
.card-head .btn,
.actions .btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.setting-card {
  margin-bottom: 0;
  padding: 20px 22px;
}

.card-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 18px;
}

.card-title h3 {
  margin: 0 0 6px;
  font-size: 15px;
}

.setting-card .card-title .hint {
  margin: 0;
  font-size: 11px;
  color: var(--ink3);
  line-height: 1.6;
}

.card-head .tag {
  flex-shrink: 0;
  margin-top: 2px;
}

.push-grid,
.company-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(280px, 0.9fr);
  gap: 26px;
  align-items: start;
}

.push-form,
.company-form {
  min-width: 0;
}

.switch-line {
  display: flex;
  align-items: center;
  gap: 9px;
  min-height: 38px;
  padding: 0 2px;
  cursor: pointer;
}

.switch-text {
  font-size: 13px;
  font-weight: 600;
  color: var(--ink2);
}

.multi-select {
  height: 112px;
  padding: 6px;
}

.field-hint {
  margin: -3px 0 0;
  font-size: 11px;
  color: var(--ink3);
}

.actions {
  display: flex;
  gap: 10px;
  margin-top: 16px;
}

.push-status {
  border-left: 1px solid var(--line);
  padding-left: 24px;
  min-height: 100%;
}

.push-status h4 {
  margin: 0 0 14px;
  font-size: 13px;
}

.empty {
  font-size: 12px;
}

.empty.small {
  padding: 16px 0;
}

.result {
  border: 1px solid;
  border-radius: 10px;
  padding: 12px 14px;
}

.result.ok {
  background: #f0fdf4;
  border-color: #bbf7d0;
}

.result.bad {
  background: #fef2f2;
  border-color: #fecaca;
}

.result strong {
  display: block;
  font-size: 13px;
}

.result.ok strong {
  color: var(--ok);
}

.result.bad strong {
  color: var(--danger);
}

.result p {
  margin: 5px 0 0;
  font-size: 12px;
  color: var(--ink2);
  word-break: break-all;
}

.result-meta {
  display: flex;
  flex-direction: column;
  gap: 9px;
  margin: 16px 0 0;
}

.result-meta > div {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
}

.result-meta dt {
  font-size: 11px;
  color: var(--ink3);
}

.result-meta dd {
  margin: 0;
  font-size: 12px;
  color: var(--ink2);
  text-align: right;
}

.doc-preview {
  background: #fffaf5;
  border: 1px solid #f5e6d8;
  border-radius: 12px;
  padding: 18px;
}

.preview-head {
  display: flex;
  align-items: center;
  gap: 12px;
}

.preview-logo {
  width: 42px;
  height: 42px;
  border-radius: 10px;
  display: grid;
  place-items: center;
  flex-shrink: 0;
  color: #fff;
  background: linear-gradient(135deg, var(--brand), var(--brand2));
  font-size: 17px;
  font-weight: 700;
}

.preview-name strong {
  display: block;
  font-size: 14px;
  line-height: 1.4;
}

.preview-name span {
  display: block;
  margin-top: 3px;
  font-size: 11px;
  color: var(--ink3);
}

.preview-meta {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin: 16px 0 0;
  padding-top: 14px;
  border-top: 1px dashed #f0dccb;
}

.preview-meta > div {
  display: flex;
  gap: 12px;
}

.preview-meta dt {
  width: 64px;
  flex-shrink: 0;
  font-size: 11px;
  color: var(--ink3);
}

.preview-meta dd {
  margin: 0;
  font-size: 12px;
  color: var(--ink2);
  word-break: break-all;
}

.preview-foot {
  margin: 14px 0 0;
  font-size: 11px;
  color: var(--ink3);
}

.field-table .col-field {
  width: 220px;
}

.field-table td strong {
  font-weight: 600;
}

.setting-card .foot-hint {
  margin: 12px 0 0;
  font-size: 11px;
  color: var(--ink3);
}

.nav-groups {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.nav-group {
  border: 1px solid var(--line);
  border-radius: 12px;
  padding: 14px 16px;
}

.nav-group-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  margin-bottom: 10px;
}

.group-name {
  display: flex;
  align-items: baseline;
  gap: 10px;
  flex-wrap: wrap;
  min-width: 0;
}

.group-name strong {
  font-size: 14px;
}

.group-name span {
  font-size: 11px;
  color: var(--ink3);
}

.nav-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  flex-shrink: 0;
}

.link-table .col-sort {
  width: 70px;
}

.link-table .col-sw {
  width: 70px;
}

.link-table .col-act {
  width: 136px;
}

.url-cell a {
  display: inline-block;
  max-width: 100%;
  color: #1d4ed8;
  font-size: 12px;
  text-decoration: none;
  word-break: break-all;
}

.url-cell a:hover {
  text-decoration: underline;
}

.op-cell {
  white-space: nowrap;
}

.op-cell .btn + .btn {
  margin-left: 6px;
}

.modal-box.wide {
  width: 520px;
}

.modal-box .actions .btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

@media (max-width: 1050px) {
  .push-grid,
  .company-grid {
    grid-template-columns: 1fr;
  }

  .push-status {
    border-left: 0;
    border-top: 1px solid var(--line);
    padding-left: 0;
    padding-top: 18px;
  }
}

@media (max-width: 680px) {
  .form-row {
    flex-direction: column;
    gap: 0;
  }

  .card-head,
  .nav-group-head {
    flex-direction: column;
    align-items: flex-start;
  }

  .field-table .col-field {
    width: 140px;
  }
}
</style>
