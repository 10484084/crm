import { defineStore } from 'pinia'
import * as authApi from '@/api/auth'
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
    isLoggedIn: (state) => Boolean(state.accessToken),
    isAdmin: (state) => state.user?.role === 'ADMIN',
    needRealname: (state) =>
      Boolean(state.accessToken) && Boolean(state.user) && state.user?.idVerified === false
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
          const user = await authApi.fetchMe()
          this.user = user
          localStorage.setItem(USER_KEY, JSON.stringify(user))
        } else {
          const result = await authApi.refreshSession()
          if (result) {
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
      const result = await authApi.login(phone, password)
      this.setSession(result.accessToken, result.user)
      return result.user
    },

    async logout() {
      try {
        await authApi.logout()
      } catch {
        // 退出登录以本地清理为准
      } finally {
        this.clearSession()
        this.ready = true
      }
    },

    async submitRealname(realName: string, idCard: string) {
      const user = await authApi.submitRealname(realName, idCard)
      this.user = user
      localStorage.setItem(USER_KEY, JSON.stringify(user))
      return user
    }
  }
})
