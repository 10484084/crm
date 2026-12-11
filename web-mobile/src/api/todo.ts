import http, { unwrap } from './http'
import type { ApiResponse, TodoView } from '@/types/api'

export type TodoScope = 'ALL' | 'TODAY' | 'TOMORROW' | 'UPCOMING' | 'OVERDUE'

export async function fetchTodos(scope: TodoScope = 'ALL'): Promise<TodoView[]> {
  const { data } = await http.get<ApiResponse<TodoView[]>>('/mobile/todos', { params: { scope } })
  return unwrap(data)
}

export async function createTodo(payload: {
  title: string
  dueAt: string
  memo?: string
}): Promise<TodoView> {
  const { data } = await http.post<ApiResponse<TodoView>>('/mobile/todos', payload)
  return unwrap(data)
}

export async function createNaturalTodo(text: string): Promise<TodoView> {
  const { data } = await http.post<ApiResponse<TodoView>>('/mobile/todos/natural', { text })
  return unwrap(data)
}

export async function toggleTodo(id: number, done: boolean): Promise<TodoView> {
  const { data } = await http.patch<ApiResponse<TodoView>>(`/mobile/todos/${id}/toggle`, { done })
  return unwrap(data)
}

export async function deleteTodo(id: number): Promise<void> {
  const { data } = await http.delete<ApiResponse<null>>(`/mobile/todos/${id}`)
  unwrap(data)
}
