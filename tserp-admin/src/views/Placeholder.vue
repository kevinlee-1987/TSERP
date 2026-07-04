<script setup lang="ts">
import { useRoute } from 'vue-router'

const route = useRoute()
</script>

<template>
  <el-empty :description="`「${route.meta?.title}」开发中，按 05-任务拆解 排期交付`" />
</template>
