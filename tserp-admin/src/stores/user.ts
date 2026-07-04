import { defineStore } from 'pinia'
import * as authApi from '@/api/auth'
import type { LoginVO } from '@/types/api'

interface UserState {
  token: string
  userId: number | null
  username: string
  realName: string
  roles: string[]
}

export const useUserStore = defineStore('user', {
  state: (): UserState => ({
    token: '',
    userId: null,
    username: '',
    realName: '',
    roles: [],
  }),
  actions: {
    async login(username: string, password: string) {
      const vo = await authApi.login({ username, password })
      this.setUser(vo)
    },
    setUser(vo: LoginVO) {
      this.token = vo.token
      this.userId = vo.userId
      this.username = vo.username
      this.realName = vo.realName
      this.roles = vo.roles
    },
    async logout() {
      try {
        await authApi.logout()
      } finally {
        this.reset()
      }
    },
    reset() {
      this.$reset()
    },
  },
  persist: true,
})
