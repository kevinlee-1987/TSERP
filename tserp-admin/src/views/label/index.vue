<script setup lang="ts">
import { ref, nextTick, watch } from 'vue'
import { ElMessage } from 'element-plus'
import JsBarcode from 'jsbarcode'
import { getItemDetail, listStockItems, type ItemDetail } from '@/api/stock'

/**
 * 标签补打（40×30mm 热敏 Code128）：
 * 扫/输 itemCode 或按 ISBN+品相批量加入 → 预览 → window.print()。
 * 无打印机集成时的补打入口。打印区 Teleport 到 body，@media print 隐藏 #app 后台布局，
 * 避免整页布局被 @page 40×30mm 切成大量空白小页。
 */

const GRADES = ['NEW', 'P10', 'P9', 'P8', 'P7', 'P6', 'P5']

const scanCode = ref('')
const batchIsbn = ref('')
const batchGrade = ref('P9')
const queue = ref<ItemDetail[]>([])
const loading = ref(false)

function price(it: ItemDetail): string {
  const p = it.listPrice ?? it.refPrice
  return p != null ? `¥${Number(p).toFixed(2)}` : ''
}

function addItem(it: ItemDetail) {
  if (queue.value.some((q) => q.itemCode === it.itemCode)) return
  queue.value.push(it)
}

async function onScan() {
  const code = scanCode.value.trim()
  if (!code) return
  loading.value = true
  try {
    const it = await getItemDetail(code)
    if (!it) {
      ElMessage.warning(`未找到一书一码：${code}`)
    } else {
      addItem(it)
      scanCode.value = ''
    }
  } catch (e: any) {
    ElMessage.error(e?.message || '查询失败')
  } finally {
    loading.value = false
  }
}

async function onBatch() {
  const isbn = batchIsbn.value.trim()
  if (!isbn) {
    ElMessage.warning('请输入 ISBN')
    return
  }
  loading.value = true
  try {
    const items = await listStockItems(isbn, batchGrade.value)
    if (!items || items.length === 0) {
      ElMessage.warning('该 ISBN + 品相在库无一书一码')
    } else {
      items.forEach(addItem)
      ElMessage.success(`加入 ${items.length} 个`)
    }
  } catch (e: any) {
    ElMessage.error(e?.message || '查询失败')
  } finally {
    loading.value = false
  }
}

function removeAt(idx: number) {
  queue.value.splice(idx, 1)
}

function clearAll() {
  queue.value = []
}

/** 队列变化后，为所有标签的 <svg>（预览 + 打印区）渲染 Code128 */
function renderBarcodes() {
  document.querySelectorAll<SVGElement>('svg.label-barcode').forEach((svg) => {
    const code = svg.dataset.code
    if (!code) return
    try {
      JsBarcode(svg, code, { format: 'CODE128', width: 1.4, height: 42, displayValue: false, margin: 0 })
    } catch {
      /* 非法码值忽略 */
    }
  })
}

watch(queue, () => nextTick(renderBarcodes), { deep: true })

function print() {
  if (queue.value.length === 0) {
    ElMessage.warning('队列为空')
    return
  }
  nextTick(() => {
    renderBarcodes()
    window.print()
  })
}
</script>

<template>
  <div class="label-page">
    <el-card shadow="never" class="ops">
      <el-row :gutter="16">
        <el-col :span="10">
          <div class="op-title">扫码/输入 一书一码</div>
          <el-input
            v-model="scanCode"
            placeholder="扫描或输入 itemCode，回车加入"
            clearable
            :disabled="loading"
            @keyup.enter="onScan"
          >
            <template #append>
              <el-button :loading="loading" @click="onScan">加入</el-button>
            </template>
          </el-input>
        </el-col>
        <el-col :span="14">
          <div class="op-title">按 ISBN + 品相 批量加入（在库件）</div>
          <div class="batch-row">
            <el-input v-model="batchIsbn" placeholder="ISBN13" clearable style="width: 220px" />
            <el-select v-model="batchGrade" style="width: 110px">
              <el-option v-for="g in GRADES" :key="g" :label="g" :value="g" />
            </el-select>
            <el-button :loading="loading" @click="onBatch">批量加入</el-button>
          </div>
        </el-col>
      </el-row>

      <div class="toolbar">
        <span class="count">待打印 {{ queue.length }} 张</span>
        <el-button type="primary" :disabled="!queue.length" @click="print">打印全部</el-button>
        <el-button :disabled="!queue.length" @click="clearAll">清空</el-button>
        <span class="tip">40×30mm 热敏；打印机纸张设为 40×30mm、边距 0、缩放 100%。</span>
      </div>
    </el-card>

    <el-table v-if="queue.length" :data="queue" size="small" class="queue-table" border>
      <el-table-column type="index" label="#" width="50" />
      <el-table-column prop="itemCode" label="一书一码" width="180" />
      <el-table-column prop="title" label="书名" min-width="200" show-overflow-tooltip />
      <el-table-column prop="isbn13" label="ISBN" width="150" />
      <el-table-column prop="conditionGrade" label="品相" width="80" />
      <el-table-column prop="locationCode" label="库位" width="120" />
      <el-table-column label="售价" width="100">
        <template #default="{ row }">{{ price(row) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="80">
        <template #default="{ $index }">
          <el-button link type="danger" @click="removeAt($index)">移除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- 屏幕预览网格 -->
    <div v-if="queue.length" class="preview-wrap">
      <div class="preview-title">预览（40×30mm）</div>
      <div class="preview-grid">
        <div v-for="it in queue" :key="'p-' + it.itemCode" class="print-label">
          <div class="lb-title">{{ it.title || it.isbn13 }}</div>
          <svg class="label-barcode" :data-code="it.itemCode"></svg>
          <div class="lb-code">{{ it.itemCode }}</div>
          <div class="lb-foot">
            <span>{{ it.conditionGrade }}<template v-if="it.locationCode"> · {{ it.locationCode }}</template></span>
            <span class="lb-price">{{ price(it) }}</span>
          </div>
        </div>
      </div>
    </div>

    <!-- 打印区：Teleport 到 body，逃离后台布局；每张标签独占一页 -->
    <Teleport to="body">
      <div class="print-area">
        <div v-for="it in queue" :key="'x-' + it.itemCode" class="print-label">
          <div class="lb-title">{{ it.title || it.isbn13 }}</div>
          <svg class="label-barcode" :data-code="it.itemCode"></svg>
          <div class="lb-code">{{ it.itemCode }}</div>
          <div class="lb-foot">
            <span>{{ it.conditionGrade }}<template v-if="it.locationCode"> · {{ it.locationCode }}</template></span>
            <span class="lb-price">{{ price(it) }}</span>
          </div>
        </div>
      </div>
    </Teleport>
  </div>
</template>

<style scoped>
.ops {
  margin-bottom: 12px;
}
.op-title {
  font-size: 13px;
  color: var(--el-text-color-secondary);
  margin-bottom: 6px;
}
.batch-row {
  display: flex;
  gap: 8px;
}
.toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 16px;
}
.toolbar .count {
  font-weight: 600;
}
.toolbar .tip {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
.queue-table {
  margin-top: 4px;
}
.preview-wrap {
  margin-top: 16px;
}
.preview-title {
  font-size: 13px;
  color: var(--el-text-color-secondary);
  margin-bottom: 8px;
}
.preview-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

/* 标签本体（预览 + 打印共用；scoped 属性随 Teleport 保留，故打印区也生效） */
.print-label {
  box-sizing: border-box;
  width: 40mm;
  height: 30mm;
  padding: 1.2mm 1.5mm;
  border: 1px dashed var(--el-border-color);
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  background: #fff;
  color: #000;
  overflow: hidden;
}
.lb-title {
  font-size: 10px;
  font-weight: 700;
  line-height: 1.15;
  max-height: 2.4em;
  overflow: hidden;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}
.label-barcode {
  width: 100%;
  height: 11mm;
  display: block;
}
.lb-code {
  font-family: 'Courier New', monospace;
  font-size: 9px;
  text-align: center;
  letter-spacing: 0.5px;
  line-height: 1;
}
.lb-foot {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  font-size: 10px;
}
.lb-price {
  font-weight: 700;
}
</style>

<!-- 全局：屏幕隐藏打印区；打印时隐藏后台布局(#app)、只出标签，每张一页 -->
<style>
.print-area {
  display: none;
}
@media print {
  @page {
    size: 40mm 30mm;
    margin: 0;
  }
  #app {
    display: none !important;
  }
  .print-area {
    display: block !important;
  }
  .print-area .print-label {
    border: none;
    page-break-after: always;
    break-after: page;
  }
}
</style>
