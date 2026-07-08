import type { RouteRecordRaw } from 'vue-router'

const Layout = () => import('@/layout/index.vue')

/** 无需登录的静态路由 */
export const constantRoutes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/login/index.vue'),
    meta: { title: '登录' },
  },
]

/**
 * 动态路由：按 meta.roles 过滤后 addRoute（roles 缺省 = 所有已登录角色可见）。
 * 菜单结构与 04 文档 A2 views 目录一一对应，页面未开发前统一挂 Placeholder。
 */
export const asyncRoutes: RouteRecordRaw[] = [
  {
    path: '/',
    component: Layout,
    redirect: '/dashboard',
    children: [
      // —— 高频操作，按业务流程排列（一级） ——
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('@/views/dashboard/index.vue'),
        meta: { title: '工作台', icon: 'Odometer' },
      },
      {
        path: 'purchase',
        name: 'Purchase',
        component: () => import('@/views/purchase/index.vue'),
        meta: { title: '采购收书', icon: 'ShoppingCart' },
      },
      {
        path: 'acquisition',
        name: 'Acquisition',
        component: () => import('@/views/acquisition/index.vue'),
        meta: { title: '收书台账', icon: 'Tickets' },
      },
      {
        path: 'catalog',
        name: 'Catalog',
        component: () => import('@/views/catalog/index.vue'),
        meta: { title: '书目中心', icon: 'Collection' },
      },
      {
        path: 'product',
        name: 'Product',
        component: () => import('@/views/product/index.vue'),
        meta: { title: '商品上架', icon: 'Goods' },
      },
      {
        path: 'stock',
        name: 'Stock',
        component: () => import('@/views/stock/index.vue'),
        meta: { title: '库存库位', icon: 'Box' },
      },
      {
        path: 'label',
        name: 'Label',
        component: () => import('@/views/label/index.vue'),
        meta: { title: '标签补打', icon: 'Printer' },
      },
      {
        path: 'order',
        name: 'Order',
        component: () => import('@/views/order/index.vue'),
        meta: { title: '订单管理', icon: 'List' },
      },
      {
        path: 'report',
        name: 'Report',
        component: () => import('@/views/report/index.vue'),
        meta: { title: '报表中心', icon: 'TrendCharts' },
      },
      // —— 低频配置，收进「系统设置」子菜单（meta.group=settings） ——
      {
        path: 'pricing',
        name: 'Pricing',
        component: () => import('@/views/pricing/index.vue'),
        meta: { title: '定价规则', icon: 'PriceTag', group: 'settings' },
      },
      {
        path: 'system',
        name: 'System',
        component: () => import('@/views/system/index.vue'),
        meta: { title: '系统管理', icon: 'Setting', roles: ['ADMIN'], group: 'settings' },
      },
    ],
  },
  { path: '/:pathMatch(.*)*', name: 'NotFound', redirect: '/' },
]

/** 按角色过滤动态路由（父级保留，子级按 meta.roles 交集过滤） */
export function filterAsyncRoutes(routes: RouteRecordRaw[], roles: string[]): RouteRecordRaw[] {
  const hasPermission = (route: RouteRecordRaw) => {
    const required = route.meta?.roles as string[] | undefined
    return !required || roles.some((r) => required.includes(r))
  }
  return routes
    .filter(hasPermission)
    .map((route) => ({
      ...route,
      children: route.children ? filterAsyncRoutes(route.children, roles) : undefined,
    })) as RouteRecordRaw[]
}
