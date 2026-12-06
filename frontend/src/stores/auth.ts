import { defineStore } from 'pinia'
import { authApi } from '@/api'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem('teamtask_token') || '',
    user: JSON.parse(localStorage.getItem('teamtask_user') || 'null') as any
  }),
  getters: {
    isLoggedIn: (state) => !!state.token,
    isPlatform: (state) => state.user?.userType === 'PLATFORM',
    isTenant: (state) => state.user?.userType === 'TENANT',
    isAdmin: (state) => ['OWNER', 'ADMIN'].includes(state.user?.role)
  },
  actions: {
    setSession(data: any) {
      this.token = data.token
      this.user = data
      localStorage.setItem('teamtask_token', data.token)
      localStorage.setItem('teamtask_user', JSON.stringify(data))
    },
    async loginPlatform(payload: any) {
      const data = await authApi.platformLogin(payload)
      this.setSession(data)
      return data
    },
    async loginTenant(payload: any) {
      const data = await authApi.login(payload)
      this.setSession(data)
      return data
    },
    async register(payload: any) {
      const data = await authApi.register(payload)
      this.setSession(data)
      return data
    },
    async fetchMe() {
      const data = await authApi.me()
      this.user = { ...(this.user || {}), ...data }
      localStorage.setItem('teamtask_user', JSON.stringify(this.user))
      return data
    },
    logout() {
      this.token = ''
      this.user = null
      localStorage.removeItem('teamtask_token')
      localStorage.removeItem('teamtask_user')
      window.location.href = '/login'
    }
  }
})
