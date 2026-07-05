<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import * as Icons from '@element-plus/icons-vue'
import router, { resetRouterAdded } from '@/router'
import { useUserStore } from '@/stores/user'
import { unreadCount } from '@/api/system'

const route = useRoute()
const vueRouter = useRouter()
const userStore = useUserStore()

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
      <div class="logo">TSERP 图书 ERP</div>
      <el-menu :default-active="route.path" router background-color="#001529" text-color="#a6adb4" active-text-color="#fff">
        <el-menu-item v-for="item in menuRoutes" :key="item.path" :index="'/' + item.path">
          <el-icon v-if="item.meta?.icon">
            <component :is="iconOf(item.meta.icon)" />
          </el-icon>
          <span>{{ item.meta?.title }}</span>
        </el-menu-item>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header class="header">
        <span class="page-title">{{ route.meta?.title }}</span>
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
  background: #001529;
}
.logo {
  height: 56px;
  line-height: 56px;
  text-align: center;
  color: #fff;
  font-weight: 600;
  font-size: 16px;
}
.aside :deep(.el-menu) {
  border-right: none;
}
.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid #e4e7ed;
  background: #fff;
}
.page-title {
  font-size: 15px;
  font-weight: 500;
  flex: 1;
}
.bell {
  margin-right: 20px;
  cursor: pointer;
}
.bell-icon {
  color: #606266;
}
.user {
  cursor: pointer;
  display: flex;
  align-items: center;
  gap: 4px;
  outline: none;
}
.main {
  background: #f5f7fa;
}
</style>
