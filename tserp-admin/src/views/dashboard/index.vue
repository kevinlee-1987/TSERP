<script setup lang="ts">
/** 工作台数字卡片：T0.2 仅占位，待后端统计接口就绪后接入（05 文档 A3） */
const cards = [
  { label: '今日入库册数', value: '-' },
  { label: '待上架', value: '-' },
  { label: '待发货', value: '-' },
  { label: '异常单', value: '-' },
]
</script>

<template>
  <el-row :gutter="16">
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
