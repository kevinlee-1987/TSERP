import { defineStore } from 'pinia'
import * as authApi from '@/api/auth'
import type { LoginVO } from '@/types/api'

interface UserState {
  token: string
  userId: number | null
  username: string
  realName: string
  roles: string[]
  perms: string[]
}

export const useUserStore = defineStore('user', {
  state: (): UserState => ({
    token: '',
    userId: null,
    username: '',
    realName: '',
    roles: [],
    perms: [],
  }),
  getters: {
    /** 是否拥有某按钮级权限码（ADMIN 通配 * 放行一切） */
    hasPerm: (state) => (code: string) =>
      state.perms.includes('*') || state.perms.includes(code),
  },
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
      this.perms = vo.perms ?? []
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
