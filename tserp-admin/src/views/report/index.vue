<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts/core'
import { BarChart, LineChart, PieChart } from 'echarts/charts'
import {
  GridComponent,
  LegendComponent,
  TitleComponent,
  TooltipComponent,
} from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import type { ComposeOption, EChartsType } from 'echarts/core'
import type { BarSeriesOption, LineSeriesOption, PieSeriesOption } from 'echarts/charts'
import type {
  GridComponentOption,
  LegendComponentOption,
  TitleComponentOption,
  TooltipComponentOption,
} from 'echarts/components'
import {
  reportAging,
  reportDaily,
  reportProfit,
  reportPurchaseValue,
  reportSorterKpi,
  type AgingRow,
  type DailyRow,
  type ProfitRow,
  type PurchaseValueRow,
  type SorterKpiRow,
} from '@/api/report'
import { CHANNEL } from '@/utils/enums'
import { useThemeStore } from '@/stores/theme'
import { ensureEchartsThemes, echartsThemeName } from '@/utils/echartsTheme'

// 按需注册：仅本页用到的图表/组件/渲染器，避免全量引入 echarts（~1.2MB）
echarts.use([BarChart, LineChart, PieChart, TitleComponent, TooltipComponent, LegendComponent, GridComponent, CanvasRenderer])

type EcOption = ComposeOption<
  | BarSeriesOption
  | LineSeriesOption
  | PieSeriesOption
  | TitleComponentOption
  | TooltipComponentOption
  | LegendComponentOption
  | GridComponentOption
>

const dailyRef = ref<HTMLDivElement>()
const salesPieRef = ref<HTMLDivElement>()
const profitRef = ref<HTMLDivElement>()
const agingRef = ref<HTMLDivElement>()
const profitRows = ref<ProfitRow[]>([])
const kpiRows = ref<SorterKpiRow[]>([])
const purchaseRows = ref<PurchaseValueRow[]>([])
const charts: EChartsType[] = []
const dailyData = ref<DailyRow[]>([])
const agingData = ref<AgingRow[]>([])
const themeStore = useThemeStore()
ensureEchartsThemes()

function mount(el: HTMLDivElement | undefined, option: EcOption) {
  if (!el) return
  const chart = echarts.init(el, echartsThemeName(themeStore.isDark))
  chart.setOption(option)
  charts.push(chart)
}

function channelLabel(code: string) {
  return CHANNEL[code]?.label ?? code
}

async function loadAndRender() {
  const [daily, profit, aging, kpi, purchase] = await Promise.all([
    reportDaily(30),
    reportProfit('channel'),
    reportAging(),
    reportSorterKpi(7),
    reportPurchaseValue(),
  ])
  profitRows.value = profit
  kpiRows.value = kpi
  purchaseRows.value = purchase
  dailyData.value = daily
  agingData.value = aging
  renderCharts()
}

/** 按当前主题重建全部图表（主题切换时复用） */
function renderCharts() {
  charts.forEach((c) => c.dispose())
  charts.length = 0
  const daily = dailyData.value
  const profit = profitRows.value
  const aging = agingData.value
  mount(dailyRef.value, {
    title: { text: '近30天 入库/出库/销售额', left: 'left', top: 0, textStyle: { fontSize: 14, fontWeight: 600 } },
    tooltip: { trigger: 'axis' },
    legend: { data: ['入库册数', '出库册数', '销售额'], top: 30, right: 0 },
    grid: { top: 64, left: 50, right: 50, bottom: 30 },
    xAxis: { type: 'category', data: daily.map((d) => d.date.slice(5)) },
    yAxis: [
      { type: 'value', name: '册' },
      { type: 'value', name: '¥' },
    ],
    series: [
      { name: '入库册数', type: 'line', data: daily.map((d) => d.inboundCount) },
      { name: '出库册数', type: 'line', data: daily.map((d) => d.outboundCount) },
      { name: '销售额', type: 'bar', yAxisIndex: 1, data: daily.map((d) => d.salesAmount) },
    ],
  })

  mount(salesPieRef.value, {
    title: { text: '渠道销售占比（收入）', left: 'left', top: 0, textStyle: { fontSize: 14, fontWeight: 600 } },
    tooltip: { trigger: 'item', formatter: '{b}: ¥{c} ({d}%)' },
    series: [{
      type: 'pie',
      radius: ['35%', '65%'],
      data: profit.map((p) => ({ name: channelLabel(p.dimension), value: p.revenue })),
    }],
  })

  mount(profitRef.value, {
    title: { text: '渠道利润构成', left: 'left', top: 0, textStyle: { fontSize: 14, fontWeight: 600 } },
    tooltip: { trigger: 'axis' },
    legend: { data: ['收入', '书成本', '平台费', '快递包材', '利润'], top: 30, type: 'scroll' },
    grid: { top: 68, left: 50, right: 20, bottom: 30 },
    xAxis: { type: 'category', data: profit.map((p) => channelLabel(p.dimension)) },
    yAxis: { type: 'value', name: '¥' },
    series: [
      { name: '收入', type: 'bar', data: profit.map((p) => p.revenue) },
      { name: '书成本', type: 'bar', stack: 'cost', data: profit.map((p) => p.bookCost) },
      { name: '平台费', type: 'bar', stack: 'cost', data: profit.map((p) => p.platformFee) },
      { name: '快递包材', type: 'bar', stack: 'cost', data: profit.map((p) => p.shipCost) },
      { name: '利润', type: 'bar', data: profit.map((p) => p.profit) },
    ],
  })

  mount(agingRef.value, {
    title: { text: '在库库龄分布', left: 'left', top: 0, textStyle: { fontSize: 14, fontWeight: 600 } },
    tooltip: { trigger: 'axis' },
    legend: { data: ['册数', '参考价值'], top: 30, right: 0 },
    grid: { top: 64, left: 50, right: 50, bottom: 30 },
    xAxis: { type: 'category', data: aging.map((a) => a.bucket) },
    yAxis: [
      { type: 'value', name: '册' },
      { type: 'value', name: '¥' },
    ],
    series: [
      { name: '册数', type: 'bar', data: aging.map((a) => a.itemCount) },
      { name: '参考价值', type: 'line', yAxisIndex: 1, data: aging.map((a) => a.refValue) },
    ],
  })
}

onMounted(loadAndRender)
watch(() => themeStore.isDark, renderCharts)
onBeforeUnmount(() => charts.forEach((c) => c.dispose()))
</script>

<template>
  <div>
    <el-row :gutter="16">
      <el-col :span="24"><el-card shadow="never"><div ref="dailyRef" class="chart chart-wide" /></el-card></el-col>
    </el-row>
    <el-row :gutter="16" class="mt">
      <el-col :span="8"><el-card shadow="never"><div ref="salesPieRef" class="chart" /></el-card></el-col>
      <el-col :span="8"><el-card shadow="never"><div ref="profitRef" class="chart" /></el-card></el-col>
      <el-col :span="8"><el-card shadow="never"><div ref="agingRef" class="chart" /></el-card></el-col>
    </el-row>
    <el-row :gutter="16" class="mt">
      <el-col :span="12">
        <el-card shadow="never">
          <template #header>分拣人效（近7天）</template>
          <el-table :data="kpiRows" size="small" border>
            <el-table-column prop="date" label="日期" width="110" />
            <el-table-column prop="sorterName" label="分拣员" />
            <el-table-column prop="inboundCount" label="入库册数" width="100" />
          </el-table>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="never">
          <template #header>渠道利润明细</template>
          <el-table :data="profitRows" size="small" border>
            <el-table-column label="渠道" width="90">
              <template #default="{ row }">{{ CHANNEL[row.dimension]?.label ?? row.dimension }}</template>
            </el-table-column>
            <el-table-column prop="orderCount" label="订单" width="70" />
            <el-table-column prop="revenue" label="收入" width="90" />
            <el-table-column prop="bookCost" label="书成本" width="90" />
            <el-table-column prop="shipCost" label="快递包材" width="90" />
            <el-table-column prop="profit" label="利润" />
          </el-table>
        </el-card>
      </el-col>
    </el-row>
    <el-row :gutter="16" class="mt">
      <el-col :span="24">
        <el-card shadow="never">
          <template #header>进货估值（供应商维度 · 孔网参考价 vs 成本）</template>
          <el-table :data="purchaseRows" size="small" border>
            <el-table-column label="供应商" min-width="140">
              <template #default="{ row }">{{ row.supplierName || '(未指定)' }}</template>
            </el-table-column>
            <el-table-column prop="batchCount" label="批次数" width="90" align="right" />
            <el-table-column prop="itemCount" label="册数" width="90" align="right" />
            <el-table-column label="孔网估值" width="130" align="right">
              <template #default="{ row }">
                <span style="color: #67c23a; font-weight: 600">¥{{ Number(row.estValue ?? 0).toFixed(2) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="成本" width="120" align="right">
              <template #default="{ row }">¥{{ Number(row.totalCost ?? 0).toFixed(2) }}</template>
            </el-table-column>
            <el-table-column label="毛估(估值-成本)" width="140" align="right">
              <template #default="{ row }">
                <span :style="{ color: (row.gross ?? 0) >= 0 ? '#67c23a' : '#f56c6c', fontWeight: 600 }">
                  {{ (row.gross ?? 0) >= 0 ? '+' : '' }}¥{{ Number(row.gross ?? 0).toFixed(2) }}
                </span>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<style scoped>
.chart {
  height: 300px;
}
.chart-wide {
  height: 320px;
}
.mt {
  margin-top: 16px;
}
</style>
