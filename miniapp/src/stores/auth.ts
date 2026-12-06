import { defineStore } from 'pinia'
import { authApi } from '@/api'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: '',
    user: null as any
  }),
  getters: {
    isLoggedIn: (state) => !!state.token,
    isTenant: (state) => state.user?.userType === 'TENANT',
    isAdmin: (state) => ['OWNER', 'ADMIN'].includes(state.user?.role),
    userId: (state) => state.user?.userId
  },
  actions: {
    restore() {
      this.token = uni.getStorageSync('teamtask_token') || ''
      const userStr = uni.getStorageSync('teamtask_user')
      this.user = userStr ? JSON.parse(userStr) : null
    },
    setSession(data: any) {
      this.token = data.token
      this.user = data
      uni.setStorageSync('teamtask_token', data.token)
      uni.setStorageSync('teamtask_user', JSON.stringify(data))
    },
    async login(payload: any) {
      const data = await authApi.login(payload)
      this.setSession(data)
      return data
    },
    async fetchMe() {
      const data = await authApi.me()
      this.user = { ...(this.user || {}), ...data }
      uni.setStorageSync('teamtask_user', JSON.stringify(this.user))
      return data
    },
    logout() {
      this.token = ''
      this.user = null
      uni.removeStorageSync('teamtask_token')
      uni.removeStorageSync('teamtask_user')
      uni.reLaunch({ url: '/pages/login/index' })
    }
  }
})
