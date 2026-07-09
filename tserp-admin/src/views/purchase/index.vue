<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  closeBatch,
  createBatch,
  deleteSupplier,
  listSuppliers,
  pageBatches,
  saveSupplier,
  type PurchaseBatch,
  type Supplier,
} from '@/api/purchase'
import { BATCH_STATUS } from '@/utils/enums'

const activeTab = ref('batch')

// ---- 收书批次 ----
const batches = ref<PurchaseBatch[]>([])
const batchTotal = ref(0)
const batchQuery = reactive({ current: 1, size: 20, status: '' })
const batchDialog = ref(false)
const batchForm = reactive({ supplierId: undefined as number | undefined, totalWeight: undefined as number | undefined, expectQty: undefined as number | undefined, totalCost: 0 })

async function loadBatches() {
  const page = await pageBatches({ ...batchQuery, status: batchQuery.status || undefined })
  batches.value = page.records
  batchTotal.value = page.total
}

function openBatch() {
  Object.assign(batchForm, { supplierId: undefined, totalWeight: undefined, expectQty: undefined, totalCost: 0 })
  batchDialog.value = true
}

async function doCreateBatch() {
  if (!batchForm.totalCost && batchForm.totalCost !== 0) return ElMessage.warning('请填写批次总成本')
  const vo = await createBatch({
    supplierId: batchForm.supplierId,
    totalWeight: batchForm.totalWeight,
    expectQty: batchForm.expectQty,
    totalCost: batchForm.totalCost,
  })
  ElMessage.success(`已创建批次 ${vo.batchNo}`)
  batchDialog.value = false
  await loadBatches()
}

async function doCloseBatch(row: PurchaseBatch) {
  await ElMessageBox.confirm(
    `确认结批「${row.batchNo}」？将按实际入库册数分摊成本（单册2位小数，除不尽差额记末件），结批后不可撤销。`,
    '结批确认',
    { type: 'warning' },
  )
  const { allocated } = await closeBatch(row.id)
  ElMessage.success(`已结批，成本分摊 ${allocated} 册`)
  await loadBatches()
}

// ---- 供应商 ----
const suppliers = ref<Supplier[]>([])
const supplierDialog = ref(false)
const supplierForm = reactive<Supplier>({ id: undefined, name: '', contact: '', remark: '' })

async function loadSuppliers() {
  suppliers.value = await listSuppliers()
}

function openSupplier(row?: Supplier) {
  Object.assign(supplierForm, row ?? { id: undefined, name: '', contact: '', remark: '' })
  supplierDialog.value = true
}

async function doSaveSupplier() {
  if (!supplierForm.name) return ElMessage.warning('请填写供应商名称')
  await saveSupplier({ ...supplierForm })
  ElMessage.success('已保存')
  supplierDialog.value = false
  await loadSuppliers()
}

async function doDeleteSupplier(row: Supplier) {
  await ElMessageBox.confirm(`确认删除供应商「${row.name}」？`, '删除确认', { type: 'warning' })
  await deleteSupplier(row.id!)
  ElMessage.success('已删除')
  await loadSuppliers()
}

function supplierName(id?: number) {
  return suppliers.value.find((s) => s.id === id)?.name
}

/** 毛估 = 孔网估值 − 总成本 */
function grossValue(row: PurchaseBatch) {
  return Number(row.estValue ?? 0) - Number(row.totalCost ?? 0)
}
function grossText(row: PurchaseBatch) {
  const g = grossValue(row)
  return `${g >= 0 ? '+' : ''}¥${g.toFixed(2)}`
}
function grossColor(row: PurchaseBatch) {
  return grossValue(row) >= 0 ? '#67c23a' : '#f56c6c'
}

onMounted(async () => {
  await Promise.all([loadSuppliers(), loadBatches()])
})
</script>

<template>
  <el-tabs v-model="activeTab">
    <el-tab-pane label="收书批次" name="batch">
      <div class="toolbar">
        <el-select v-model="batchQuery.status" placeholder="全部状态" clearable style="width: 140px" @change="loadBatches">
          <el-option v-for="(v, k) in BATCH_STATUS" :key="k" :label="v.label" :value="k" />
        </el-select>
        <el-button @click="loadBatches">查询</el-button>
        <el-button type="primary" @click="openBatch">创建收书批次</el-button>
      </div>
      <el-table :data="batches" border>
        <el-table-column prop="batchNo" label="批次号" width="180" />
        <el-table-column label="供应商" min-width="140">
          <template #default="{ row }">{{ row.supplierName ?? supplierName(row.supplierId) ?? '—' }}</template>
        </el-table-column>
        <el-table-column prop="totalWeight" label="总重(kg)" width="100" />
        <el-table-column prop="expectQty" label="预估册" width="90" />
        <el-table-column prop="actualQty" label="实收册" width="90" />
        <el-table-column prop="totalCost" label="总成本" width="110" />
        <el-table-column prop="unitCost" label="单册成本" width="100" />
        <el-table-column label="孔网估值" width="120" align="right">
          <template #default="{ row }">
            <span class="est">¥{{ Number(row.estValue ?? 0).toFixed(2) }}</span>
            <div class="muted">{{ row.itemCount ?? 0 }} 册</div>
          </template>
        </el-table-column>
        <el-table-column label="毛估(估值-成本)" width="130" align="right">
          <template #default="{ row }">
            <span :style="{ color: grossColor(row), fontWeight: 600 }">{{ grossText(row) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="BATCH_STATUS[row.status]?.type" size="small">
              {{ BATCH_STATUS[row.status]?.label ?? row.status }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="170" />
        <el-table-column label="操作" width="100">
          <template #default="{ row }">
            <el-button v-if="row.status === 'receiving'" link type="primary" @click="doCloseBatch(row)">结批</el-button>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        v-model:current-page="batchQuery.current"
        :page-size="batchQuery.size"
        :total="batchTotal"
        layout="total, prev, pager, next"
        class="pager"
        @current-change="loadBatches"
      />
    </el-tab-pane>

    <el-tab-pane label="供应商" name="supplier">
      <div class="toolbar">
        <el-button type="primary" @click="openSupplier()">新增供应商</el-button>
      </div>
      <el-table :data="suppliers" border>
        <el-table-column prop="name" label="名称" min-width="160" />
        <el-table-column prop="contact" label="联系方式" width="200" />
        <el-table-column prop="remark" label="备注" show-overflow-tooltip />
        <el-table-column label="操作" width="160">
          <template #default="{ row }">
            <el-button link type="primary" @click="openSupplier(row)">编辑</el-button>
            <el-button link type="danger" @click="doDeleteSupplier(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-tab-pane>
  </el-tabs>

  <el-dialog v-model="batchDialog" title="创建收书批次" width="440px">
    <el-form label-width="100px">
      <el-form-item label="供应商">
        <el-select v-model="batchForm.supplierId" placeholder="选择供应商" clearable style="width: 100%">
          <el-option v-for="s in suppliers" :key="s.id" :label="s.name" :value="s.id!" />
        </el-select>
      </el-form-item>
      <el-form-item label="总重量(kg)">
        <el-input-number v-model="batchForm.totalWeight" :min="0" :precision="2" controls-position="right" style="width: 100%" />
      </el-form-item>
      <el-form-item label="预估册数">
        <el-input-number v-model="batchForm.expectQty" :min="0" controls-position="right" style="width: 100%" />
      </el-form-item>
      <el-form-item label="批次总成本">
        <el-input-number v-model="batchForm.totalCost" :min="0" :precision="2" controls-position="right" style="width: 100%" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="batchDialog = false">取消</el-button>
      <el-button type="primary" @click="doCreateBatch">创建</el-button>
    </template>
  </el-dialog>

  <el-dialog v-model="supplierDialog" :title="supplierForm.id ? '编辑供应商' : '新增供应商'" width="440px">
    <el-form label-width="90px">
      <el-form-item label="名称"><el-input v-model="supplierForm.name" /></el-form-item>
      <el-form-item label="联系方式"><el-input v-model="supplierForm.contact" /></el-form-item>
      <el-form-item label="备注"><el-input v-model="supplierForm.remark" type="textarea" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="supplierDialog = false">取消</el-button>
      <el-button type="primary" @click="doSaveSupplier">保存</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.toolbar {
  display: flex;
  gap: 12px;
  align-items: center;
  margin-bottom: 12px;
}
.pager {
  margin-top: 12px;
  justify-content: flex-end;
}
.muted {
  color: #909399;
  font-size: 12px;
}
.est {
  color: #67c23a;
  font-weight: 600;
}
</style>
