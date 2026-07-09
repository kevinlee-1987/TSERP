<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  aiSummary,
  blacklist,
  importIsbnFile,
  importIsbns,
  pageCatalog,
  saveCatalog,
  unblacklist,
  type CatalogSaveRequest,
  type CatalogVO,
  type ImportResult,
  type IsbnImportItem,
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
  import: '批量导入',
}

const rows = ref<CatalogVO[]>([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ current: 1, size: 20, keyword: '', status: '', filled: '' })

const drawer = ref(false)
const saving = ref(false)
const aiLoading = ref(false)
const summaryIsAiDraft = ref(false)
const form = reactive<CatalogSaveRequest>({ isbn13: '', title: '' })

async function load() {
  loading.value = true
  try {
    const page = await pageCatalog({
      current: query.current,
      size: query.size,
      keyword: query.keyword || undefined,
      status: query.status || undefined,
      filled: query.filled === '' ? undefined : query.filled === 'true',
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

// ---- 批量导入 ----
const importVisible = ref(false)
const importText = ref('')
const importing = ref(false)
const importProgress = ref(0)
const importResult = ref<ImportResult | null>(null)

function parseItems(text: string): IsbnImportItem[] {
  const items: IsbnImportItem[] = []
  for (const raw of text.split(/\r?\n/)) {
    const line = raw.trim()
    if (!line) continue
    const cols = line.split(/[,\t;]/).map((s) => s.trim())
    const isbn13 = cols[0].replace(/[-\s]/g, '')
    if (!isbn13) continue
    items.push({
      isbn13,
      title: cols[1] || undefined,
      author: cols[2] || undefined,
      publisher: cols[3] || undefined,
      pubYear: cols[4] ? Number(cols[4]) || undefined : undefined,
    })
  }
  return items
}

const serverFile = ref<File | null>(null)
const uploadPct = ref(0)

function onServerFile(ev: Event) {
  serverFile.value = (ev.target as HTMLInputElement).files?.[0] ?? null
}

async function doServerImport() {
  if (!serverFile.value) return ElMessage.warning('请先选择文件')
  importing.value = true
  uploadPct.value = 0
  importResult.value = null
  try {
    importResult.value = await importIsbnFile(serverFile.value, (p) => (uploadPct.value = p))
    const r = importResult.value
    ElMessage.success(`导入完成：新建 ${r.created}，重复 ${r.duplicated}，非法 ${r.invalid}`)
    load()
  } finally {
    importing.value = false
  }
}

async function doImport() {
  const items = parseItems(importText.value)
  if (!items.length) return ElMessage.warning('没有可导入的 ISBN')
  importing.value = true
  importProgress.value = 0
  importResult.value = null
  const agg: ImportResult = { created: 0, duplicated: 0, invalid: 0 }
  const size = 1000
  try {
    for (let i = 0; i < items.length; i += size) {
      const r = await importIsbns(items.slice(i, i + size))
      agg.created += r.created
      agg.duplicated += r.duplicated
      agg.invalid += r.invalid
      importProgress.value = Math.round((Math.min(i + size, items.length) / items.length) * 100)
    }
    importResult.value = agg
    ElMessage.success(`导入完成：新建 ${agg.created}，重复 ${agg.duplicated}，非法 ${agg.invalid}`)
    load()
  } finally {
    importing.value = false
  }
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
      <el-select v-model="query.filled" placeholder="补全状态" clearable style="width: 130px" @change="load">
        <el-option label="已补全" value="true" />
        <el-option label="待补全" value="false" />
      </el-select>
      <el-button @click="load">查询</el-button>
      <el-button type="primary" @click="importVisible = true">批量导入 ISBN</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border style="width: 100%">
      <el-table-column label="封面" width="58" align="center">
        <template #default="{ row }">
          <el-popover
            v-if="row.coverUrl"
            placement="right"
            trigger="hover"
            :width="200"
            :show-after="120"
          >
            <template #reference>
              <img :src="row.coverUrl" class="cover-thumb" />
            </template>
            <img :src="row.coverUrl" class="cover-big" />
          </el-popover>
          <span v-else class="muted">—</span>
        </template>
      </el-table-column>
      <el-table-column prop="isbn13" label="ISBN" width="140" fixed="left" />
      <el-table-column prop="title" label="书名" min-width="180" show-overflow-tooltip fixed="left" />
      <el-table-column prop="subtitle" label="副标题" width="160" show-overflow-tooltip>
        <template #default="{ row }">{{ row.subtitle || '—' }}</template>
      </el-table-column>
      <el-table-column prop="author" label="作者" width="140" show-overflow-tooltip>
        <template #default="{ row }">{{ row.author || '—' }}</template>
      </el-table-column>
      <el-table-column prop="translator" label="译者" width="120" show-overflow-tooltip>
        <template #default="{ row }">{{ row.translator || '—' }}</template>
      </el-table-column>
      <el-table-column prop="publisher" label="出版社" width="150" show-overflow-tooltip>
        <template #default="{ row }">{{ row.publisher || '—' }}</template>
      </el-table-column>
      <el-table-column prop="edition" label="版次" width="90">
        <template #default="{ row }">{{ row.edition || '—' }}</template>
      </el-table-column>
      <el-table-column prop="pubYear" label="出版年" width="88" align="center">
        <template #default="{ row }">{{ row.pubYear || '—' }}</template>
      </el-table-column>
      <el-table-column prop="binding" label="装帧" width="90">
        <template #default="{ row }">{{ row.binding || '—' }}</template>
      </el-table-column>
      <el-table-column prop="pages" label="页数" width="78" align="right">
        <template #default="{ row }">{{ row.pages || '—' }}</template>
      </el-table-column>
      <el-table-column label="原定价" width="90" align="right">
        <template #default="{ row }">{{ row.origPrice != null ? `¥${row.origPrice}` : '—' }}</template>
      </el-table-column>
      <el-table-column label="孔网价(低/中/高)" width="150" align="right">
        <template #default="{ row }">
          <span v-if="row.priceMin != null">¥{{ row.priceMin }} / {{ row.priceMedian }} / {{ row.priceMax }}</span>
          <span v-else class="muted">—</span>
        </template>
      </el-table-column>
      <el-table-column label="在售" width="70" align="center">
        <template #default="{ row }">{{ row.onSaleCount ?? '—' }}</template>
      </el-table-column>
      <el-table-column label="简介" width="66" align="center">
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
      <el-table-column label="操作" width="120" fixed="right">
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

    <el-dialog v-model="importVisible" title="ISBN 批量导入" width="600px">
      <el-tabs>
        <el-tab-pane label="大文件（服务端）">
          <p class="import-hint">
            上传清单/dump 文件（.txt / .csv），服务端流式抽 ISBN-13 建档，应对几百万级。<br>
            原始超大 dump（如 Open Library）请先用 <code>tools/extract-isbn.py</code> 本地抽取成 ISBN 清单再上传。
          </p>
          <input type="file" accept=".csv,.txt" @change="onServerFile" />
          <el-progress
            v-if="importing && uploadPct < 100"
            :percentage="uploadPct"
            style="margin-top: 10px"
          />
          <p v-else-if="importing" class="import-hint" style="margin-top: 8px">
            上传完成，服务端处理中…（大文件请耐心等待）
          </p>
          <div style="margin-top: 12px">
            <el-button type="primary" :loading="importing" @click="doServerImport">上传并导入</el-button>
          </div>
        </el-tab-pane>

        <el-tab-pane label="少量粘贴">
          <p class="import-hint">
            每行一个 ISBN；或 CSV：<code>ISBN,书名,作者,出版社,出版年</code>。适合几千条以内。
          </p>
          <el-input
            v-model="importText"
            type="textarea"
            :rows="8"
            placeholder="9787020002207&#10;9787536692930&#10;9787506365437,活着,余华"
          />
          <el-progress v-if="importing" :percentage="importProgress" style="margin-top: 10px" />
          <div style="margin-top: 12px">
            <el-button type="primary" :loading="importing" @click="doImport">粘贴导入</el-button>
          </div>
        </el-tab-pane>
      </el-tabs>

      <div v-if="importResult" class="import-hint" style="margin-top: 8px">
        结果：新建 <b>{{ importResult.created }}</b>，重复 <b>{{ importResult.duplicated }}</b>，非法
        <b>{{ importResult.invalid }}</b>
      </div>
      <template #footer>
        <el-button @click="importVisible = false">关闭</el-button>
      </template>
    </el-dialog>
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
.muted {
  color: #c0c4cc;
}
.cover-thumb {
  width: 34px;
  height: 46px;
  object-fit: cover;
  border-radius: 3px;
  display: block;
  margin: 0 auto;
  cursor: zoom-in;
}
.cover-big {
  width: 184px;
  display: block;
  border-radius: 4px;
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
.import-hint {
  color: #909399;
  font-size: 12px;
  line-height: 1.6;
  margin: 0 0 8px;
}
.import-hint code {
  background: #f2f3f5;
  padding: 1px 4px;
  border-radius: 3px;
}
</style>
