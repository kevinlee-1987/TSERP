<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  aiSummary,
  blacklist,
  pageCatalog,
  saveCatalog,
  unblacklist,
  type CatalogSaveRequest,
  type CatalogVO,
} from '@/api/catalog'

const STATUS: Record<string, { label: string; type?: 'success' | 'warning' | 'danger' | 'info' }> = {
  normal: { label: '正常', type: 'success' },
  pending: { label: '待建档', type: 'warning' },
  blacklist: { label: '黑名单', type: 'danger' },
}
const SOURCE: Record<string, string> = {
  kongfz: '孔网',
  juhe: '聚合数据',
  manual: '人工',
  ai: 'AI补全',
}

const rows = ref<CatalogVO[]>([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ current: 1, size: 20, keyword: '', status: '' })

const drawer = ref(false)
const saving = ref(false)
const aiLoading = ref(false)
const summaryIsAiDraft = ref(false)
const form = reactive<CatalogSaveRequest>({ isbn13: '', title: '' })

async function load() {
  loading.value = true
  try {
    const page = await pageCatalog({
      ...query,
      keyword: query.keyword || undefined,
      status: query.status || undefined,
    })
    rows.value = page.records
    total.value = page.total
  } finally {
    loading.value = false
  }
}

function openEdit(row: CatalogVO) {
  Object.assign(form, JSON.parse(JSON.stringify(row)))
  form.summaryFromAi = false
  summaryIsAiDraft.value = false
  drawer.value = true
}

async function handleAiSummary() {
  if (!form.id) return
  aiLoading.value = true
  try {
    form.summary = await aiSummary(form.id)
    summaryIsAiDraft.value = true
    ElMessage.success('已生成草稿，请核对后保存（保存即人工确认，来源标 AI）')
  } finally {
    aiLoading.value = false
  }
}

async function handleSave() {
  if (!form.title) {
    ElMessage.warning('书名不能为空')
    return
  }
  saving.value = true
  try {
    await saveCatalog({ ...form, summaryFromAi: summaryIsAiDraft.value })
    ElMessage.success('已保存')
    drawer.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function toggleBlacklist(row: CatalogVO) {
  const black = row.status !== 'blacklist'
  await ElMessageBox.confirm(`${black ? '拉黑' : '取消拉黑'}《${row.title}》？`, '提示', { type: 'warning' })
  await (black ? blacklist(row.id) : unblacklist(row.id))
  ElMessage.success('已更新')
  await load()
}

onMounted(load)
</script>

<template>
  <div>
    <div class="toolbar">
      <el-input v-model="query.keyword" placeholder="ISBN / 书名 / 作者" clearable style="width: 240px" @keyup.enter="load" />
      <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 130px" @change="load">
        <el-option v-for="(item, code) in STATUS" :key="code" :label="item.label" :value="code" />
      </el-select>
      <el-button @click="load">查询</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border>
      <el-table-column prop="isbn13" label="ISBN" width="140" />
      <el-table-column prop="title" label="书名" show-overflow-tooltip />
      <el-table-column prop="author" label="作者" width="160" show-overflow-tooltip />
      <el-table-column prop="publisher" label="出版社" width="160" show-overflow-tooltip />
      <el-table-column label="简介" width="70">
        <template #default="{ row }">{{ row.summary ? '有' : '缺' }}</template>
      </el-table-column>
      <el-table-column label="来源" width="90">
        <template #default="{ row }">{{ SOURCE[row.source] ?? row.source }}</template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="STATUS[row.status]?.type" size="small">{{ STATUS[row.status]?.label ?? row.status }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="130">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link :type="row.status === 'blacklist' ? 'success' : 'danger'" @click="toggleBlacklist(row)">
            {{ row.status === 'blacklist' ? '解禁' : '拉黑' }}
          </el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination
      v-model:current-page="query.current"
      :page-size="query.size"
      :total="total"
      layout="total, prev, pager, next"
      class="pager"
      @current-change="load"
    />

    <el-drawer v-model="drawer" :title="`编辑书目 · ${form.isbn13}`" size="520px">
      <el-form label-width="80px">
        <el-form-item label="书名"><el-input v-model="form.title" /></el-form-item>
        <el-form-item label="作者"><el-input v-model="form.author" /></el-form-item>
        <el-form-item label="译者"><el-input v-model="form.translator" /></el-form-item>
        <el-form-item label="出版社"><el-input v-model="form.publisher" /></el-form-item>
        <el-form-item label="版次"><el-input v-model="form.edition" style="width: 120px" /></el-form-item>
        <el-form-item label="出版年"><el-input-number v-model="form.pubYear" :min="1900" :max="2100" /></el-form-item>
        <el-form-item label="页数"><el-input-number v-model="form.pages" :min="1" /></el-form-item>
        <el-form-item label="原定价"><el-input-number v-model="form.origPrice" :min="0" :precision="2" /></el-form-item>
        <el-form-item label="简介">
          <el-input v-model="form.summary" type="textarea" :rows="5" @input="summaryIsAiDraft = false" />
          <div class="ai-row">
            <el-button size="small" type="warning" plain :loading="aiLoading" @click="handleAiSummary">
              ✨ AI 补全简介
            </el-button>
            <span v-if="summaryIsAiDraft" class="ai-hint">AI 草稿 — 保存即确认采用（来源将标 AI）</span>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="drawer = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
      </template>
    </el-drawer>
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
.ai-row {
  margin-top: 6px;
  display: flex;
  align-items: center;
  gap: 8px;
}
.ai-hint {
  color: #e6a23c;
  font-size: 12px;
}
</style>
