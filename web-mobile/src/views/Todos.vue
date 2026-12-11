<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { showConfirmDialog, showToast } from 'vant'
import { createNaturalTodo, createTodo, deleteTodo, fetchTodos, toggleTodo, type TodoScope } from '@/api/todo'
import { errorMessage } from '@/api/http'
import type { TodoView } from '@/types/api'
import PageBar from '@/components/PageBar.vue'

const route = useRoute()
const initialScope = route.query.filter === 'tomorrow' ? 'TOMORROW' : route.query.filter === 'today' ? 'TODAY' : 'ALL'
const scope = ref<TodoScope>(initialScope as TodoScope)
const list = ref<TodoView[]>([])
const loading = ref(false)
const showCreate = ref(false)
const showPicker = ref(false)
const naturalText = ref('')
const naturalSubmitting = ref(false)
const form = ref({
  title: '',
  dueAt: new Date(Date.now() + 60 * 60 * 1000),
  memo: ''
})

const tabs: Array<{ key: TodoScope; label: string }> = [
  { key: 'ALL', label: '全部' },
  { key: 'TODAY', label: '今日' },
  { key: 'TOMORROW', label: '明日' },
  { key: 'UPCOMING', label: '近期' },
  { key: 'OVERDUE', label: '逾期' }
]

const activeLabel = computed(() => tabs.find(item => item.key === scope.value)?.label || '全部')

async function load() {
  loading.value = true
  try {
    list.value = await fetchTodos(scope.value)
  } catch (error) {
    showToast(errorMessage(error))
  } finally {
    loading.value = false
  }
}

function openCreate() {
  form.value = {
    title: '',
    dueAt: new Date(Date.now() + 60 * 60 * 1000),
    memo: ''
  }
  showCreate.value = true
}

function formatDate(date: Date) {
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')} ${String(date.getHours()).padStart(2, '0')}:${String(date.getMinutes()).padStart(2, '0')}`
}

function formatDue(value: string) {
  return new Date(value).toLocaleString('zh-CN', { month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hour12: false })
}

function sourceLabel(source: string) {
  return source === 'NATURAL' ? '自然语言' : source === 'CUSTOMER_FOLLOW' ? '客户跟进' : '手动'
}

async function submitCreate() {
  if (!form.value.title.trim()) {
    showToast('请输入待办内容')
    return
  }
  loading.value = true
  try {
    await createTodo({
      title: form.value.title.trim(),
      dueAt: form.value.dueAt.toISOString(),
      memo: form.value.memo.trim() || undefined
    })
    showToast('待办已创建')
    showCreate.value = false
    await load()
  } catch (error) {
    showToast(errorMessage(error))
  } finally {
    loading.value = false
  }
}

async function submitNatural() {
  const text = naturalText.value.trim()
  if (!text) {
    showToast('请输入自然语言待办')
    return
  }
  naturalSubmitting.value = true
  try {
    const todo = await createNaturalTodo(text)
    naturalText.value = ''
    showToast(`已安排：${formatDue(todo.dueAt)}`)
    await load()
  } catch (error) {
    showToast(errorMessage(error))
  } finally {
    naturalSubmitting.value = false
  }
}

async function onToggle(todo: TodoView, done: boolean) {
  try {
    const updated = await toggleTodo(todo.id, done)
    list.value = list.value.map(item => (item.id === todo.id ? updated : item))
  } catch (error) {
    showToast(errorMessage(error))
  }
}

async function onDelete(todo: TodoView) {
  try {
    await showConfirmDialog({ title: '删除待办', message: `确认删除「${todo.title}」？` })
  } catch {
    return
  }
  await deleteTodo(todo.id)
  list.value = list.value.filter(item => item.id !== todo.id)
  showToast('已删除')
}

watch(scope, load)
onMounted(load)
</script>

<template>
  <PageBar title="待办" sub="把今天要跟进的事安排明白">
    <button class="bar-add" type="button" aria-label="新建待办" @click="openCreate">
      <van-icon name="plus" />
    </button>
  </PageBar>

  <div class="screen todos-page">
    <div class="chips">
      <button
        v-for="item in tabs"
        :key="item.key"
        class="chip"
        type="button"
        :class="{ on: scope === item.key }"
        @click="scope = item.key"
      >
        {{ item.label }}
      </button>
    </div>

    <div class="card todo-card">
      <div v-if="loading" class="loading">
        <van-loading size="18">加载中…</van-loading>
      </div>
      <div v-else-if="list.length === 0" class="empty">
        {{ activeLabel }}暂无待办，点右下角 + 新建
      </div>
      <template v-else>
        <div
          v-for="todo in list"
          :key="todo.id"
          class="row todo-row"
          :class="{ done: todo.done }"
        >
          <button
            class="td-check"
            type="button"
            :class="{ checked: todo.done }"
            :aria-label="todo.done ? '取消完成' : '标记完成'"
            @click="onToggle(todo, !todo.done)"
          >
            {{ todo.done ? '✓' : '' }}
          </button>
          <div class="body">
            <div class="t">{{ todo.title }}</div>
            <div class="d">
              <span
                class="td-date"
                :class="{ late: !todo.done && new Date(todo.dueAt).getTime() < Date.now() }"
              >
                {{ formatDue(todo.dueAt) }}
              </span>
              <span class="src">· {{ sourceLabel(todo.source) }}</span>
            </div>
            <div v-if="todo.memo" class="d memo">{{ todo.memo }}</div>
          </div>
          <div class="right">
            <span class="tag" :class="todo.done ? 'gray' : 'orange'">
              {{ todo.done ? '已完成' : '待办' }}
            </span>
            <button class="row-del" type="button" @click="onDelete(todo)">删除</button>
          </div>
        </div>
      </template>
    </div>

    <button class="fab" type="button" aria-label="新建待办" @click="openCreate">+</button>
  </div>

  <van-popup v-model:show="showCreate" position="bottom" round :style="{ overflow: 'hidden' }">
    <div class="sheet todo-sheet">
      <h3>新建待办</h3>
      <p class="hint">也可以用一句话安排，例如“明天下午3点联系王总”。</p>

      <div class="fi">
        <label>自然语言快速安排</label>
        <div class="nl-row">
          <input
            v-model="naturalText"
            type="text"
            enterkeyhint="send"
            placeholder="例如：明天下午3点联系王总"
            @keyup.enter="submitNatural"
          />
          <button class="btn mini" type="button" :disabled="naturalSubmitting" @click="submitNatural">
            {{ naturalSubmitting ? '生成中…' : '生成' }}
          </button>
        </div>
      </div>

      <div class="divider" />

      <div class="fi">
        <label>待办内容 *</label>
        <input v-model="form.title" type="text" maxlength="200" placeholder="如：回访 张记餐饮" />
      </div>

      <div class="fi">
        <label>提醒时间 *</label>
        <input
          class="picker-input"
          type="text"
          readonly
          :value="formatDate(form.dueAt)"
          placeholder="请选择提醒时间"
          @click="showPicker = true"
        />
      </div>

      <div class="fi">
        <label>备注（选填）</label>
        <textarea v-model="form.memo" maxlength="500" placeholder="补充事项详情，如：确认报价方案与到货时间" />
      </div>

      <div class="actions">
        <button class="btn ghost" type="button" @click="showCreate = false">取消</button>
        <button class="btn" type="button" :disabled="loading" @click="submitCreate">
          {{ loading ? '保存中…' : '保存待办' }}
        </button>
      </div>
    </div>
  </van-popup>

  <van-popup v-model:show="showPicker" position="bottom" round>
    <van-datetime-picker
      v-model="form.dueAt"
      type="datetime"
      title="选择提醒时间"
      :min-date="new Date()"
      :max-date="new Date(2030, 11, 31)"
      @confirm="showPicker = false"
      @cancel="showPicker = false"
    />
  </van-popup>
</template>

<style scoped>
.todos-page {
  padding-bottom: 96px;
}

.bar-add {
  width: 30px;
  height: 30px;
  border-radius: 50%;
  border: 0;
  padding: 0;
  background: rgba(255, 255, 255, 0.18);
  color: #fff;
  font-size: 17px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.bar-add:active {
  background: rgba(255, 255, 255, 0.32);
}

.todo-card {
  padding: 0 14px;
}

.loading {
  display: flex;
  justify-content: center;
  padding: 30px 0;
}

.todo-row {
  align-items: flex-start;
  padding: 13px 0;
}

.todo-row .td-check {
  margin-top: 1px;
  padding: 0;
}

.todo-row .body {
  padding-top: 1px;
}

.todo-row .t {
  font-size: 13px;
  font-weight: 600;
  white-space: normal;
  line-height: 1.4;
  word-break: break-word;
}

.todo-row .d {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px;
  margin-top: 4px;
  white-space: normal;
  line-height: 1.5;
}

.todo-row .td-date {
  font-size: 11px;
  color: var(--ink3);
}

.todo-row .td-date.late {
  color: var(--danger);
  font-weight: 600;
}

.todo-row .src {
  font-size: 11px;
  color: var(--ink3);
}

.todo-row .memo {
  color: var(--ink2);
  word-break: break-word;
}

.todo-row .right {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 6px;
  padding-top: 1px;
}

.todo-row .right .tag {
  white-space: nowrap;
}

.row-del {
  border: 0;
  background: none;
  padding: 0;
  font-size: 11px;
  color: var(--ink3);
  cursor: pointer;
}

.row-del:active {
  color: var(--danger);
}

.todo-sheet {
  padding-bottom: 22px;
}

.nl-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.nl-row input {
  flex: 1;
  min-width: 0;
}

.nl-row .btn.mini {
  flex-shrink: 0;
  padding: 10px 14px;
  font-size: 12px;
  border-radius: 10px;
}

.nl-row .btn.mini:disabled {
  opacity: 0.6;
}

.picker-input {
  cursor: pointer;
}

.actions .btn {
  flex: 1;
  width: auto;
  margin-top: 0;
}

.actions .btn:disabled {
  opacity: 0.6;
}
</style>
