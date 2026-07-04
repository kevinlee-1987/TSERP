<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  deleteArea,
  deleteLocation,
  listAreas,
  pageLocations,
  saveArea,
  saveLocation,
  type StockLocation,
  type StorageArea,
} from '@/api/stock'

const AREA_TYPES: Record<string, string> = {
  SHELF: '上架区',
  TEMP: '暂存区',
  AFTER_SALE: '售后区',
  SCRAP: '报废区',
}

const activeTab = ref('location')
const areas = ref<StorageArea[]>([])
const locations = ref<StockLocation[]>([])
const total = ref(0)
const query = reactive({ current: 1, size: 50, areaId: undefined as number | undefined, keyword: '' })

const areaDialog = ref(false)
const areaForm = reactive<StorageArea>({ code: '', name: '', type: 'SHELF' })
const locDialog = ref(false)
const locForm = reactive<StockLocation>({ code: '', areaId: 0, capacity: 50 })

async function loadAreas() {
  areas.value = await listAreas()
}

async function loadLocations() {
  const page = await pageLocations({ ...query, keyword: query.keyword || undefined })
  locations.value = page.records
  total.value = page.total
}

function openAreaCreate() {
  Object.assign(areaForm, { id: undefined, code: '', name: '', type: 'SHELF' })
  areaDialog.value = true
}

function openAreaEdit(row: StorageArea) {
  Object.assign(areaForm, row)
  areaDialog.value = true
}

async function handleAreaSave() {
  await saveArea({ ...areaForm })
  ElMessage.success('已保存')
  areaDialog.value = false
  await loadAreas()
}

async function handleAreaDelete(row: StorageArea) {
  await ElMessageBox.confirm(`删除库区 ${row.code}？`, '提示', { type: 'warning' })
  await deleteArea(row.id!)
  ElMessage.success('已删除')
  await loadAreas()
}

function openLocCreate() {
  Object.assign(locForm, { id: undefined, code: '', areaId: areas.value[0]?.id ?? 0, capacity: 50 })
  locDialog.value = true
}

function openLocEdit(row: StockLocation) {
  Object.assign(locForm, row)
  locDialog.value = true
}

async function handleLocSave() {
  if (!locForm.areaId) {
    ElMessage.warning('请选择所属库区')
    return
  }
  await saveLocation({ ...locForm })
  ElMessage.success('已保存')
  locDialog.value = false
  await loadLocations()
}

async function handleLocDelete(row: StockLocation) {
  await ElMessageBox.confirm(`删除库位 ${row.code}？`, '提示', { type: 'warning' })
  await deleteLocation(row.id!)
  ElMessage.success('已删除')
  await loadLocations()
}

function areaName(id: number) {
  const area = areas.value.find((a) => a.id === id)
  return area ? `${area.code} ${area.name ?? ''}` : id
}

onMounted(async () => {
  await loadAreas()
  await loadLocations()
})
</script>

<template>
  <el-tabs v-model="activeTab">
    <el-tab-pane label="库位管理" name="location">
      <div class="toolbar">
        <el-select v-model="query.areaId" placeholder="全部库区" clearable style="width: 180px" @change="loadLocations">
          <el-option v-for="a in areas" :key="a.id" :label="`${a.code} ${a.name ?? ''}`" :value="a.id!" />
        </el-select>
        <el-input v-model="query.keyword" placeholder="库位编码" clearable style="width: 180px" @keyup.enter="loadLocations" />
        <el-button @click="loadLocations">查询</el-button>
        <el-button type="primary" @click="openLocCreate">新增库位</el-button>
      </div>
      <el-table :data="locations" border>
        <el-table-column prop="code" label="库位编码" width="160" />
        <el-table-column label="所属库区">
          <template #default="{ row }">{{ areaName(row.areaId) }}</template>
        </el-table-column>
        <el-table-column prop="capacity" label="容量" width="90" />
        <el-table-column prop="itemCount" label="在位册数" width="100" />
        <el-table-column label="操作" width="140">
          <template #default="{ row }">
            <el-button link type="primary" @click="openLocEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="handleLocDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        v-model:current-page="query.current"
        :page-size="query.size"
        :total="total"
        layout="total, prev, pager, next"
        class="pager"
        @current-change="loadLocations"
      />
    </el-tab-pane>

    <el-tab-pane label="库区管理" name="area">
      <div class="toolbar">
        <el-button type="primary" @click="openAreaCreate">新增库区</el-button>
      </div>
      <el-table :data="areas" border>
        <el-table-column prop="code" label="库区编码" width="140" />
        <el-table-column prop="name" label="名称" />
        <el-table-column label="类型" width="120">
          <template #default="{ row }">{{ AREA_TYPES[row.type] ?? row.type }}</template>
        </el-table-column>
        <el-table-column label="操作" width="140">
          <template #default="{ row }">
            <el-button link type="primary" @click="openAreaEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="handleAreaDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-tab-pane>

    <el-tab-pane label="库存查询" name="query">
      <el-empty description="库存查询（聚合视图+单册时间线）随 T2.4 交付" />
    </el-tab-pane>
  </el-tabs>

  <el-dialog v-model="areaDialog" :title="areaForm.id ? '编辑库区' : '新增库区'" width="420px">
    <el-form label-width="80px">
      <el-form-item label="编码"><el-input v-model="areaForm.code" placeholder="A01" /></el-form-item>
      <el-form-item label="名称"><el-input v-model="areaForm.name" /></el-form-item>
      <el-form-item label="类型">
        <el-select v-model="areaForm.type">
          <el-option v-for="(label, value) in AREA_TYPES" :key="value" :label="label" :value="value" />
        </el-select>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="areaDialog = false">取消</el-button>
      <el-button type="primary" @click="handleAreaSave">保存</el-button>
    </template>
  </el-dialog>

  <el-dialog v-model="locDialog" :title="locForm.id ? '编辑库位' : '新增库位'" width="420px">
    <el-form label-width="80px">
      <el-form-item label="编码"><el-input v-model="locForm.code" placeholder="A01-03-05（区-架-层）" /></el-form-item>
      <el-form-item label="库区">
        <el-select v-model="locForm.areaId">
          <el-option v-for="a in areas" :key="a.id" :label="`${a.code} ${a.name ?? ''}`" :value="a.id!" />
        </el-select>
      </el-form-item>
      <el-form-item label="容量"><el-input-number v-model="locForm.capacity" :min="1" :max="999" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="locDialog = false">取消</el-button>
      <el-button type="primary" @click="handleLocSave">保存</el-button>
    </template>
  </el-dialog>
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
</style>
