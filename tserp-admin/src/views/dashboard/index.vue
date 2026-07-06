<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  Box,
  Collection,
  Goods,
  Sell,
  ShoppingCart,
  Tickets,
  TrendCharts,
  Van,
  WarnTriangleFilled,
} from '@element-plus/icons-vue'
import type { Component } from 'vue'
import { getDashboardStats, type DashboardStats } from '@/api/dashboard'
import { useUserStore } from '@/stores/user'

interface Kpi {
  key: keyof DashboardStats
  label: string
  unit: string
  hint: string
  icon: Component
  accent: string
  route: string
}

const kpis = ref<Kpi[]>([
  { key: 'todayInbound', label: '今日入库', unit: '册', hint: '分拣入库当日累计', icon: Box, accent: '#2563eb', route: '/stock' },
  { key: 'pendingListing', label: '待上架', unit: '册', hint: '已入库未上架', icon: Goods, accent: '#0d9488', route: '/product' },
  { key: 'pendingShip', label: '待发货', unit: '单', hint: '已付款待出库', icon: Van, accent: '#d97706', route: '/order' },
  { key: 'abnormalOrder', label: '异常单', unit: '单', hint: '需人工处理', icon: WarnTriangleFilled, accent: '#dc2626', route: '/order' },
])
const values = ref<Record<string, string>>({})
const loading = ref(false)

const quicks: { label: string; icon: Component; route: string }[] = [
  { label: '采购收书', icon: ShoppingCart, route: '/purchase' },
  { label: '收书台账', icon: Tickets, route: '/acquisition' },
  { label: '书目中心', icon: Collection, route: '/catalog' },
  { label: '商品上架', icon: Goods, route: '/product' },
  { label: '库存库位', icon: Box, route: '/stock' },
  { label: '报表中心', icon: TrendCharts, route: '/report' },
]

const router = useRouter()
const userStore = useUserStore()

const greeting = computed(() => {
  const h = new Date().getHours()
  if (h < 6) return '夜深了'
  if (h < 12) return '上午好'
  if (h < 14) return '中午好'
  if (h < 18) return '下午好'
  return '晚上好'
})
const today = computed(() =>
  new Intl.DateTimeFormat('zh-CN', { month: 'long', day: 'numeric', weekday: 'long' }).format(new Date()),
)

function go(route: string) {
  router.push(route)
}

onMounted(async () => {
  loading.value = true
  try {
    const stats = await getDashboardStats()
    values.value = Object.fromEntries(kpis.value.map((k) => [k.key, String(stats[k.key])]))
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <div class="dash">
    <header class="dash-head">
      <div>
        <h1 class="hello">{{ greeting }}，{{ userStore.realName || userStore.username }}</h1>
        <p class="sub">{{ today }} · 二手图书 ERP 工作台</p>
      </div>
      <el-button type="primary" :icon="Sell" round @click="go('/report')">查看报表</el-button>
    </header>

    <section v-loading="loading" class="kpi-grid">
      <button
        v-for="k in kpis"
        :key="k.key"
        class="kpi"
        :style="{ '--accent': k.accent }"
        @click="go(k.route)"
      >
        <div class="kpi-top">
          <span class="kpi-chip"><el-icon :size="20"><component :is="k.icon" /></el-icon></span>
          <el-icon class="kpi-go"><component :is="TrendCharts" /></el-icon>
        </div>
        <div class="kpi-label">{{ k.label }}</div>
        <div class="kpi-value tabular">
          {{ values[k.key] ?? '—' }}<span class="kpi-unit">{{ k.unit }}</span>
        </div>
        <div class="kpi-hint">{{ k.hint }}</div>
      </button>
    </section>

    <section class="block">
      <div class="block-title">快捷入口</div>
      <div class="quick-grid">
        <button v-for="q in quicks" :key="q.route" class="quick" @click="go(q.route)">
          <el-icon :size="22"><component :is="q.icon" /></el-icon>
          <span>{{ q.label }}</span>
        </button>
      </div>
    </section>
  </div>
</template>

<style scoped>
.dash {
  display: flex;
  flex-direction: column;
  gap: 24px;
}

/* —— 欢迎头 —— */
.dash-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.hello {
  margin: 0;
  font-size: 24px;
  font-weight: 700;
  letter-spacing: -0.02em;
  color: var(--el-text-color-primary);
}
.sub {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

/* —— KPI 磁贴 —— */
.kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
}
.kpi {
  position: relative;
  text-align: left;
  padding: 20px;
  border: 1px solid var(--el-border-color-light);
  border-radius: 16px;
  background: var(--el-bg-color);
  box-shadow: 0 1px 2px rgb(16 24 40 / 0.03), 0 12px 28px -18px rgb(16 24 40 / 0.28);
  cursor: pointer;
  overflow: hidden;
  transition: transform 0.42s cubic-bezier(0.32, 0.72, 0, 1),
    box-shadow 0.42s cubic-bezier(0.32, 0.72, 0, 1), border-color 0.3s ease;
}
/* 顶部极细强调线（签名细节） */
.kpi::before {
  content: '';
  position: absolute;
  inset: 0 0 auto 0;
  height: 3px;
  background: var(--accent);
  opacity: 0.9;
  transform: scaleX(0.28);
  transform-origin: left;
  transition: transform 0.42s cubic-bezier(0.32, 0.72, 0, 1);
}
.kpi:hover {
  transform: translateY(-3px);
  box-shadow: 0 2px 4px rgb(16 24 40 / 0.04), 0 22px 40px -20px rgb(16 24 40 / 0.4);
  border-color: color-mix(in srgb, var(--accent) 40%, var(--el-border-color));
}
.kpi:hover::before {
  transform: scaleX(1);
}
.kpi:active {
  transform: translateY(-1px) scale(0.995);
}
.kpi-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 18px;
}
.kpi-chip {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 46px;
  height: 46px;
  border-radius: 13px;
  color: var(--accent);
  background: color-mix(in srgb, var(--accent) 13%, transparent);
  box-shadow: inset 0 1px 0 rgb(255 255 255 / 0.12);
}
.kpi-go {
  color: var(--el-text-color-placeholder);
  opacity: 0;
  transform: translateX(-4px);
  transition: opacity 0.3s ease, transform 0.3s ease;
}
.kpi:hover .kpi-go {
  opacity: 0.7;
  transform: translateX(0);
}
.kpi-label {
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.06em;
  color: var(--el-text-color-secondary);
}
.kpi-value {
  margin-top: 4px;
  font-size: 34px;
  font-weight: 700;
  line-height: 1.05;
  letter-spacing: -0.02em;
  color: var(--el-text-color-primary);
}
.kpi-unit {
  margin-left: 4px;
  font-size: 14px;
  font-weight: 500;
  color: var(--el-text-color-secondary);
}
.kpi-hint {
  margin-top: 8px;
  font-size: 12px;
  color: var(--el-text-color-placeholder);
}

/* —— 快捷入口 —— */
.block-title {
  font-size: 13px;
  font-weight: 600;
  letter-spacing: 0.04em;
  color: var(--el-text-color-secondary);
  margin-bottom: 12px;
}
.quick-grid {
  display: grid;
  grid-template-columns: repeat(6, 1fr);
  gap: 12px;
}
.quick {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10px;
  padding: 20px 12px;
  border: 1px solid var(--el-border-color-light);
  border-radius: 14px;
  background: var(--el-bg-color);
  color: var(--el-text-color-regular);
  font-size: 13px;
  cursor: pointer;
  transition: transform 0.35s cubic-bezier(0.32, 0.72, 0, 1),
    border-color 0.3s ease, color 0.3s ease, box-shadow 0.35s ease;
}
.quick .el-icon {
  color: var(--el-text-color-secondary);
  transition: color 0.3s ease, transform 0.35s cubic-bezier(0.32, 0.72, 0, 1);
}
.quick:hover {
  transform: translateY(-2px);
  border-color: color-mix(in srgb, var(--el-color-primary) 45%, var(--el-border-color));
  color: var(--el-color-primary);
  box-shadow: 0 14px 30px -20px rgb(16 24 40 / 0.35);
}
.quick:hover .el-icon {
  color: var(--el-color-primary);
  transform: scale(1.08);
}

@media (max-width: 1100px) {
  .kpi-grid {
    grid-template-columns: repeat(2, 1fr);
  }
  .quick-grid {
    grid-template-columns: repeat(3, 1fr);
  }
}
@media (max-width: 640px) {
  .kpi-grid,
  .quick-grid {
    grid-template-columns: 1fr 1fr;
  }
}
</style>
