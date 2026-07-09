import * as echarts from 'echarts/core'

/** 图表配色：与强调色系一致的专业分类色板 */
const LIGHT = {
  color: ['#2563eb', '#06b6d4', '#f59e0b', '#ef4444', '#8b5cf6', '#10b981', '#64748b'],
  backgroundColor: 'transparent',
  textStyle: { color: '#4b5563' },
  title: { textStyle: { color: '#1f2329', fontWeight: 600 } },
  legend: { textStyle: { color: '#4b5563' } },
  categoryAxis: {
    axisLine: { lineStyle: { color: '#d1d5db' } },
    axisLabel: { color: '#6b7280' },
    splitLine: { lineStyle: { color: '#f2f4f7' } },
  },
  valueAxis: {
    axisLine: { lineStyle: { color: '#d1d5db' } },
    axisLabel: { color: '#6b7280' },
    splitLine: { lineStyle: { color: '#f2f4f7' } },
  },
}

const DARK = {
  color: ['#4f83f0', '#22d3ee', '#fbbf24', '#f87171', '#a78bfa', '#34d399', '#94a3b8'],
  backgroundColor: 'transparent',
  textStyle: { color: '#9aa4b2' },
  title: { textStyle: { color: '#e6e9ee', fontWeight: 600 } },
  legend: { textStyle: { color: '#9aa4b2' } },
  categoryAxis: {
    axisLine: { lineStyle: { color: '#2a323d' } },
    axisLabel: { color: '#8a94a3' },
    splitLine: { lineStyle: { color: '#232a33' } },
  },
  valueAxis: {
    axisLine: { lineStyle: { color: '#2a323d' } },
    axisLabel: { color: '#8a94a3' },
    splitLine: { lineStyle: { color: '#232a33' } },
  },
}

let registered = false
export function ensureEchartsThemes() {
  if (registered) return
  echarts.registerTheme('tserp', LIGHT)
  echarts.registerTheme('tserp-dark', DARK)
  registered = true
}

export function echartsThemeName(isDark: boolean): string {
  return isDark ? 'tserp-dark' : 'tserp'
}
