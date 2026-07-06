<script setup lang="ts">
/** 拾贝图书ERP 品牌标记：双色开卷书，可缩放，浅/暗背景均清晰 */
defineProps<{ size?: number }>()
</script>

<template>
  <svg
    :width="size ?? 28"
    :height="size ?? 28"
    viewBox="0 0 48 48"
    fill="none"
    xmlns="http://www.w3.org/2000/svg"
    role="img"
    aria-label="拾贝图书ERP"
  >
    <!-- 左页（深蓝）-->
    <path
      d="M23 14C18.4 11.2 11.6 10.4 7.3 11.1 6.6 11.2 6 11.9 6 12.7V35.1C6 36.1 6.9 36.9 7.9 36.7 12.1 35.9 18.6 36.6 23 39.2Z"
      fill="#2563eb"
    />
    <!-- 右页（亮蓝）-->
    <path
      d="M25 14C29.6 11.2 36.4 10.4 40.7 11.1 41.4 11.2 42 11.9 42 12.7V35.1C42 36.1 41.1 36.9 40.1 36.7 35.9 35.9 29.4 36.6 25 39.2Z"
      fill="#5b93f6"
    />
    <!-- 书脊 -->
    <path d="M24 13.5V39" stroke="#1e3a8a" stroke-width="1.8" stroke-linecap="round" opacity="0.35" />
    <!-- 左页内容线 -->
    <path
      d="M10.5 18.6C13.6 18.3 16.6 18.8 19.2 20.1M10.5 23.2C13.4 22.9 16.3 23.4 18.8 24.6"
      stroke="#ffffff"
      stroke-width="1.5"
      stroke-linecap="round"
      opacity="0.6"
    />
  </svg>
</template>
