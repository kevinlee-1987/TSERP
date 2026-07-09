import { defineStore } from 'pinia'

export type ThemeMode = 'light' | 'dark' | 'auto'

function systemDark(): boolean {
  return window.matchMedia?.('(prefers-color-scheme: dark)').matches ?? false
}

/** 主题：浅色 / 暗色 / 跟随系统，切换即写 html.dark，pinia 持久化 */
export const useThemeStore = defineStore('theme', {
  state: () => ({ mode: 'light' as ThemeMode }),
  getters: {
    isDark(state): boolean {
      return state.mode === 'dark' || (state.mode === 'auto' && systemDark())
    },
  },
  actions: {
    apply() {
      document.documentElement.classList.toggle('dark', this.isDark)
    },
    setMode(m: ThemeMode) {
      this.mode = m
      this.apply()
    },
    /** 顶栏按钮：浅 ⇄ 暗 两态切换 */
    toggle() {
      this.setMode(this.isDark ? 'light' : 'dark')
    },
    init() {
      this.apply()
      window.matchMedia?.('(prefers-color-scheme: dark)').addEventListener('change', () => {
        if (this.mode === 'auto') this.apply()
      })
    },
  },
  persist: true,
})
