<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { ElMessageBox } from 'element-plus'
import { useRoute, useRouter } from 'vue-router'
// 显式引入用到的图标（菜单 route.meta.icon 有限集 + 顶栏静态图标），
// 避免 `import * as Icons` 把全部 ~1500 图标打进包。新增菜单图标须在此登记。
import {
  Odometer,
  ShoppingCart,
  Tickets,
  Collection,
  Goods,
  Box,
  Printer,
  List,
  TrendCharts,
  PriceTag,
  Setting,
  Sunny,
  Moon,
  Bell,
  ArrowDown,
} from '@element-plus/icons-vue'

const Icons: Record<string, unknown> = {
  Odometer,
  ShoppingCart,
  Tickets,
  Collection,
  Goods,
  Box,
  Printer,
  List,
  TrendCharts,
  PriceTag,
  Setting,
  Sunny,
  Moon,
  Bell,
  ArrowDown,
}
import router, { resetRouterAdded } from '@/router'
import { useUserStore } from '@/stores/user'
import { useThemeStore } from '@/stores/theme'
import { unreadCount } from '@/api/system'
import BrandLogo from '@/components/BrandLogo.vue'

const route = useRoute()
const vueRouter = useRouter()
const userStore = useUserStore()
const themeStore = useThemeStore()

// 消息中心未读角标（60s 轮询；非 ADMIN 无系统管理权限则静默失败）
const unread = ref(0)
let unreadTimer: number | undefined

async function refreshUnread() {
  try {
    unread.value = await unreadCount()
  } catch {
    unread.value = 0
  }
}

onMounted(() => {
  refreshUnread()
  unreadTimer = window.setInterval(refreshUnread, 60000)
})
onUnmounted(() => window.clearInterval(unreadTimer))

/** 从已注册路由中取出布局子路由作为菜单项 */
const menuRoutes = computed(() =>
  (vueRouter.getRoutes().find((r) => r.path === '/')?.children ?? []).filter((r) => r.meta?.title),
)

/** 低频配置收进子菜单：meta.group 相同的归到同一子菜单 */
const GROUPS: Record<string, { title: string; icon: string }> = {
  settings: { title: '系统设置', icon: 'Setting' },
}

interface MenuLeaf {
  path: string
  title?: string
  icon?: string
}
type MenuNode =
  | ({ kind: 'item' } & MenuLeaf)
  | { kind: 'group'; key: string; title: string; icon: string; children: MenuLeaf[] }

const menuTree = computed<MenuNode[]>(() => {
  const nodes: MenuNode[] = []
  const groupPos: Record<string, number> = {}
  for (const r of menuRoutes.value) {
    const g = r.meta?.group as string | undefined
    const leaf: MenuLeaf = {
      path: r.path,
      title: r.meta?.title as string | undefined,
      icon: r.meta?.icon as string | undefined,
    }
    if (g && GROUPS[g]) {
      if (groupPos[g] === undefined) {
        groupPos[g] = nodes.length
        nodes.push({ kind: 'group', key: g, title: GROUPS[g].title, icon: GROUPS[g].icon, children: [leaf] })
      } else {
        ;(nodes[groupPos[g]] as { kind: 'group'; children: MenuLeaf[] }).children.push(leaf)
      }
    } else {
      nodes.push({ kind: 'item', ...leaf })
    }
  }
  return nodes
})

function iconOf(name?: unknown) {
  return name ? (Icons as Record<string, unknown>)[name as string] : undefined
}

async function handleLogout() {
  await ElMessageBox.confirm('确定退出登录吗？', '提示', { type: 'warning' })
  await userStore.logout()
  resetRouterAdded()
  router.push('/login')
}
</script>

<template>
  <el-container class="layout">
    <el-aside width="200px" class="aside">
      <div class="logo"><BrandLogo :size="24" /><span>拾贝图书ERP</span></div>
      <el-menu :default-active="route.path" router class="side-menu">
        <template v-for="node in menuTree" :key="node.kind === 'group' ? node.key : node.path">
          <el-sub-menu v-if="node.kind === 'group'" :index="node.key">
            <template #title>
              <el-icon><component :is="iconOf(node.icon)" /></el-icon>
              <span>{{ node.title }}</span>
            </template>
            <el-menu-item v-for="c in node.children" :key="c.path" :index="'/' + c.path">
              <el-icon v-if="c.icon"><component :is="iconOf(c.icon)" /></el-icon>
              <span>{{ c.title }}</span>
            </el-menu-item>
          </el-sub-menu>
          <el-menu-item v-else :index="'/' + node.path">
            <el-icon v-if="node.icon"><component :is="iconOf(node.icon)" /></el-icon>
            <span>{{ node.title }}</span>
          </el-menu-item>
        </template>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header class="header">
        <span class="page-title">{{ route.meta?.title }}</span>
        <el-tooltip :content="themeStore.isDark ? '切换浅色' : '切换暗色'" placement="bottom">
          <el-icon :size="18" class="theme-toggle" @click="themeStore.toggle()">
            <component :is="themeStore.isDark ? Icons.Sunny : Icons.Moon" />
          </el-icon>
        </el-tooltip>
        <el-badge :value="unread" :hidden="unread === 0" class="bell" @click="vueRouter.push('/system')">
          <el-icon :size="18" class="bell-icon"><component :is="Icons.Bell" /></el-icon>
        </el-badge>
        <el-dropdown @command="handleLogout">
          <span class="user">
            {{ userStore.realName || userStore.username }}
            <el-icon><component :is="Icons.ArrowDown" /></el-icon>
          </span>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="logout">退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </el-header>
      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<style scoped>
.layout {
  height: 100%;
}
.aside {
  background: var(--app-sidebar-bg);
  border-right: 1px solid var(--app-sidebar-border);
  transition: background-color 0.2s ease, border-color 0.2s ease;
}
.logo {
  height: 56px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  color: var(--app-sidebar-logo);
  font-weight: 700;
  font-size: 16px;
  letter-spacing: 0.4px;
  border-bottom: 1px solid var(--app-sidebar-border);
}
.logo svg {
  flex-shrink: 0;
}
/* 令牌驱动的侧边菜单配色，圆角胶囊选中态（商业感） */
.side-menu {
  border-right: none;
  padding: 8px;
  --el-menu-bg-color: var(--app-sidebar-bg);
  --el-menu-text-color: var(--app-sidebar-text);
  --el-menu-hover-bg-color: var(--app-sidebar-active-bg);
  --el-menu-active-color: var(--app-sidebar-text-active);
}
.side-menu :deep(.el-menu-item),
.side-menu :deep(.el-sub-menu__title) {
  height: 44px;
  line-height: 44px;
  margin-bottom: 2px;
  border-radius: 8px;
}
.side-menu :deep(.el-menu-item.is-active) {
  background: var(--app-sidebar-active-bg);
  font-weight: 600;
}
.header {
  display: flex;
  align-items: center;
  gap: 4px;
  border-bottom: 1px solid var(--app-header-border);
  background: var(--app-header-bg);
  transition: background-color 0.2s ease, border-color 0.2s ease;
}
.page-title {
  font-size: 15px;
  font-weight: 600;
  flex: 1;
  color: var(--el-text-color-primary);
}
.theme-toggle {
  cursor: pointer;
  color: var(--el-text-color-regular);
  margin-right: 16px;
}
.theme-toggle:hover {
  color: var(--el-color-primary);
}
.bell {
  margin-right: 20px;
  cursor: pointer;
}
.bell-icon {
  color: var(--el-text-color-regular);
}
.user {
  cursor: pointer;
  display: flex;
  align-items: center;
  gap: 4px;
  outline: none;
  color: var(--el-text-color-primary);
}
.main {
  background: var(--el-bg-color-page);
  transition: background-color 0.2s ease;
}
</style>
