<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { getDashboardStats, type DashboardStats } from '@/api/dashboard'

/** 工作台数字卡片：接后端统计接口（03 文档 A3） */
interface Card {
  key: keyof DashboardStats
  label: string
  value: string
}
const cards = ref<Card[]>([
  { key: 'todayInbound', label: '今日入库册数', value: '-' },
  { key: 'pendingListing', label: '待上架', value: '-' },
  { key: 'pendingShip', label: '待发货', value: '-' },
  { key: 'abnormalOrder', label: '异常单', value: '-' },
])

const loading = ref(false)

onMounted(async () => {
  loading.value = true
  try {
    const stats = await getDashboardStats()
    cards.value = cards.value.map((c) => ({ ...c, value: String(stats[c.key]) }))
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <el-row v-loading="loading" :gutter="16">
    <el-col v-for="card in cards" :key="card.label" :span="6">
      <el-card>
        <div class="card-label">{{ card.label }}</div>
        <div class="card-value">{{ card.value }}</div>
      </el-card>
    </el-col>
  </el-row>
</template>

<style scoped>
.card-label {
  color: #909399;
  font-size: 13px;
}
.card-value {
  font-size: 28px;
  font-weight: 600;
  margin-top: 8px;
}
</style>
