import { defineStore } from 'pinia'
import * as adminApi from '@/api/admin'
import { ACCESS_TOKEN_KEY, USER_KEY } from '@/api/http'
import type { UserProfile } from '@/types/api'

interface AuthState {
  accessToken: string
  user: UserProfile | null
  ready: boolean
}

function storedUser(): UserProfile | null {
  const raw = localStorage.getItem(USER_KEY)
  if (!raw) return null
  try {
    return JSON.parse(raw) as UserProfile
  } catch {
    return null
  }
}

export const useAuthStore = defineStore('auth', {
  state: (): AuthState => ({
    accessToken: localStorage.getItem(ACCESS_TOKEN_KEY) ?? '',
    user: storedUser(),
    ready: false
  }),

  getters: {
    isLoggedIn: (state) => Boolean(state.accessToken)
  },

  actions: {
    setSession(token: string, user: UserProfile) {
      this.accessToken = token
      this.user = user
      localStorage.setItem(ACCESS_TOKEN_KEY, token)
      localStorage.setItem(USER_KEY, JSON.stringify(user))
    },

    clearSession() {
      this.accessToken = ''
      this.user = null
      localStorage.removeItem(ACCESS_TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
    },

    async bootstrap() {
      if (this.ready) return
      try {
        if (this.accessToken) {
          const user = await adminApi.fetchMe()
          if (user.role !== 'ADMIN') {
            this.clearSession()
          } else {
            this.user = user
            localStorage.setItem(USER_KEY, JSON.stringify(user))
          }
        } else {
          const result = await adminApi.refreshSession()
          if (result && result.user.role === 'ADMIN') {
            this.setSession(result.accessToken, result.user)
          } else {
            this.clearSession()
          }
        }
      } catch {
        this.clearSession()
      } finally {
        this.ready = true
      }
    },

    async login(phone: string, password: string) {
      const result = await adminApi.adminLogin(phone, password)
      this.setSession(result.accessToken, result.user)
      return result.user
    },

    async logout() {
      try {
        await adminApi.logout()
      } catch {
        // 以本地清理为准
      } finally {
        this.clearSession()
        this.ready = true
      }
    }
  }
})
