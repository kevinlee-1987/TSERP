import type { App, Directive } from 'vue'
import { useUserStore } from '@/stores/user'

/**
 * v-perm 按钮级权限指令：无权限则从 DOM 移除元素。
 * 用法：<el-button v-perm="'system:user:add'">新建</el-button>
 *      <el-button v-perm="['a','b']">…</el-button>（拥有其一即可）
 * ADMIN 通配 * 放行一切（见 store hasPerm）。
 */
const perm: Directive<HTMLElement, string | string[]> = {
  mounted(el, binding) {
    const userStore = useUserStore()
    const codes = Array.isArray(binding.value) ? binding.value : [binding.value]
    const allowed = codes.length === 0 || codes.some((c) => userStore.hasPerm(c))
    if (!allowed) {
      el.parentNode?.removeChild(el)
    }
  },
}

export function setupDirectives(app: App) {
  app.directive('perm', perm)
}
