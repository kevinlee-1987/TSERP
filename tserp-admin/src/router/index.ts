import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { asyncRoutes, constantRoutes, filterAsyncRoutes } from './routes'

const router = createRouter({
  history: createWebHistory(),
  routes: constantRoutes,
})

/** 动态路由是否已注册（登录后 / 刷新后首跳时注册一次） */
let routesAdded = false

router.beforeEach((to) => {
  const userStore = useUserStore()

  if (!userStore.token) {
    routesAdded = false
    if (to.path === '/login') return true
    return { path: '/login', query: { redirect: to.fullPath } }
  }

  if (to.path === '/login') return { path: '/' }

  if (!routesAdded) {
    filterAsyncRoutes(asyncRoutes, userStore.roles).forEach((route) => router.addRoute(route))
    routesAdded = true
    return { ...to, replace: true }
  }
  return true
})

/** 退出登录后调用，下次登录重新按角色注册 */
export function resetRouterAdded() {
  routesAdded = false
}

export default router
