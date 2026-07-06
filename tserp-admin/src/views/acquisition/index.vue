<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { pageLedger, type AcquisitionLedgerVO } from '@/api/acquisition'

const SUGGESTION: Record<string, { label: string; type?: 'success' | 'warning' | 'danger' | 'info' }> = {
  BUY: { label: '收', type: 'success' },
  REJECT: { label: '不收', type: 'danger' },
  RARE: { label: '高价书', type: 'warning' },
  MANUAL: { label: '人工', type: 'info' },
}
const DECISION: Record<string, { label: string; type: 'success' | 'info' }> = {
  TAKEN: { label: '收', type: 'success' },
  SKIPPED: { label: '不收', type: 'info' },
}

const rows = ref<AcquisitionLedgerVO[]>([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ current: 1, size: 20, isbn: '', decision: '' })

async function load() {
  loading.value = true
  try {
    const page = await pageLedger({
      ...query,
      isbn: query.isbn || undefined,
      decision: query.decision || undefined,
    })
    rows.value = page.records
    total.value = page.total
  } finally {
    loading.value = false
  }
}

function money(v?: number) {
  return v == null ? '-' : `¥${v.toFixed(2)}`
}

onMounted(load)
</script>

<template>
  <div>
    <div class="toolbar">
      <el-input
        v-model="query.isbn"
        placeholder="按 ISBN 精确过滤"
        clearable
        style="width: 200px"
        @keyup.enter="load"
      />
      <el-select v-model="query.decision" placeholder="全部决定" clearable style="width: 130px" @change="load">
        <el-option v-for="(item, code) in DECISION" :key="code" :label="item.label" :value="code" />
      </el-select>
      <el-button @click="load">查询</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border>
      <el-table-column prop="scannedAt" label="扫描时间" width="160" />
      <el-table-column prop="isbn13" label="ISBN" width="140" />
      <el-table-column prop="title" label="书名" show-overflow-tooltip />
      <el-table-column prop="buyerName" label="收书员" width="100" />
      <el-table-column prop="grade" label="品相" width="70" />
      <el-table-column label="系统建议" width="90">
        <template #default="{ row }">
          <el-tag v-if="row.suggestion" :type="SUGGESTION[row.suggestion]?.type" size="small">
            {{ SUGGESTION[row.suggestion]?.label ?? row.suggestion }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="孔网中位" width="90">
        <template #default="{ row }">{{ money(row.medianPrice) }}</template>
      </el-table-column>
      <el-table-column label="建议价" width="90">
        <template #default="{ row }">{{ money(row.suggestBuyPrice) }}</template>
      </el-table-column>
      <el-table-column label="实际收购" width="90">
        <template #default="{ row }">
          <span :class="{ actual: row.actualBuyPrice != null }">{{ money(row.actualBuyPrice) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="决定" width="80">
        <template #default="{ row }">
          <el-tag :type="DECISION[row.decision]?.type ?? 'info'" size="small">
            {{ DECISION[row.decision]?.label ?? row.decision }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="device" label="设备" width="100" show-overflow-tooltip />
    </el-table>

    <el-pagination
      v-model:current-page="query.current"
      :page-size="query.size"
      :total="total"
      layout="total, prev, pager, next"
      class="pager"
      @current-change="load"
    />
  </div>
</template>

<style scoped>
.toolbar {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
}
.pager {
  margin-top: 12px;
  justify-content: flex-end;
}
.actual {
  color: #67c23a;
  font-weight: 600;
}
</style>
