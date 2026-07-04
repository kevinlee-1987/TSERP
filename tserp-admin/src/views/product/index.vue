<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  listPending,
  mockCalls,
  offShelf,
  pageListings,
  publish,
  type ListingVO,
  type MockCall,
  type PendingListing,
} from '@/api/listing'
import { listStockItems, type ItemDetail } from '@/api/stock'
import { CHANNEL, CONDITION_GRADE } from '@/utils/enums'

const LISTING_STATUS: Record<string, { label: string; type?: 'success' | 'warning' | 'danger' | 'info' | 'primary' }> = {
  DRAFT: { label: '草稿', type: 'info' },
  PENDING: { label: '待审核', type: 'warning' },
  ON_SALE: { label: '在售', type: 'success' },
  SOLD_OUT: { label: '售罄', type: 'warning' },
  OFF_SHELF: { label: '下架', type: 'info' },
  FAILED: { label: '失败', type: 'danger' },
}

const activeTab = ref('workbench')

// ---- 待上架队列（左）----
const pending = ref<PendingListing[]>([])
const selected = ref<PendingListing | null>(null)

// ---- 发布表单（右）----
const form = reactive({
  mode: 'AGGR' as 'AGGR' | 'SINGLE',
  channels: ['KONGFZ'] as string[],
  price: undefined as number | undefined,
  titleTemplate: '{title} {grade} 二手正版',
  bookItemId: undefined as number | undefined,
})
const singleItems = ref<ItemDetail[]>([])
const publishing = ref(false)

const titlePreview = computed(() => {
  if (!selected.value) return ''
  return form.titleTemplate
    .replace('{title}', selected.value.title ?? selected.value.isbn13)
    .replace('{author}', '')
    .replace('{grade}', CONDITION_GRADE[selected.value.conditionGrade]?.label ?? selected.value.conditionGrade)
    .replace('{isbn}', selected.value.isbn13)
    .trim()
})

async function loadPending() {
  pending.value = await listPending()
  if (selected.value) {
    const still = pending.value.find(
      (p) => p.isbn13 === selected.value!.isbn13 && p.conditionGrade === selected.value!.conditionGrade,
    )
    if (!still) selected.value = null
  }
}

async function select(row: PendingListing) {
  selected.value = row
  form.mode = row.suggestMode
  form.price = row.refPrice
  form.bookItemId = undefined
  singleItems.value = await listStockItems(row.isbn13, row.conditionGrade)
}

async function doPublish() {
  if (!selected.value) return
  if (!form.channels.length) {
    ElMessage.warning('请选择渠道')
    return
  }
  if (form.mode === 'SINGLE' && !form.bookItemId) {
    ElMessage.warning('SINGLE 模式请选择具体一册')
    return
  }
  publishing.value = true
  try {
    const result = await publish({
      mode: form.mode,
      isbn13: selected.value.isbn13,
      conditionGrade: selected.value.conditionGrade,
      bookItemId: form.mode === 'SINGLE' ? form.bookItemId : undefined,
      channels: form.channels,
      price: form.price,
      titleTemplate: form.titleTemplate,
    })
    const failed = result.filter((r) => r.status === 'FAILED')
    if (failed.length) {
      ElMessage.warning(`${result.length - failed.length} 个渠道成功，${failed.length} 个失败`)
    } else {
      ElMessage.success(`已发布到 ${result.length} 个渠道`)
    }
    await loadPending()
    await loadListings()
  } finally {
    publishing.value = false
  }
}

// ---- 发布记录 ----
const listings = ref<ListingVO[]>([])
const listingTotal = ref(0)
const listingQuery = reactive({ current: 1, size: 20, channel: '', status: '', mode: '' })

async function loadListings() {
  const page = await pageListings({
    ...listingQuery,
    channel: listingQuery.channel || undefined,
    status: listingQuery.status || undefined,
    mode: listingQuery.mode || undefined,
  })
  listings.value = page.records
  listingTotal.value = page.total
}

async function handleOffShelf(row: ListingVO) {
  await ElMessageBox.confirm(`下架 ${row.channel} 的「${row.title}」？`, '提示', { type: 'warning' })
  await offShelf(row.id)
  ElMessage.success('已下架')
  await loadListings()
}

// ---- 补货记录（Mock 留痕）----
const calls = ref<MockCall[]>([])

async function loadCalls() {
  calls.value = (await mockCalls(100)).filter((c) => c.action === 'updateStock').reverse()
}

onMounted(async () => {
  await Promise.all([loadPending(), loadListings()])
})
</script>

<template>
  <el-tabs v-model="activeTab" @tab-change="(t: string) => t === 'replenish' && loadCalls()">
    <el-tab-pane label="上架工作台" name="workbench">
      <el-row :gutter="16">
        <el-col :span="9">
          <el-card shadow="never">
            <template #header>
              <div class="card-header">
                <span>待上架队列（{{ pending.length }}）</span>
                <el-button link type="primary" @click="loadPending">刷新</el-button>
              </div>
            </template>
            <el-table
              :data="pending"
              highlight-current-row
              @current-change="(row: PendingListing | null) => row && select(row)"
            >
              <el-table-column prop="isbn13" label="ISBN" width="130" />
              <el-table-column prop="title" label="书名" show-overflow-tooltip />
              <el-table-column label="品相" width="72">
                <template #default="{ row }">
                  <el-tag :type="CONDITION_GRADE[row.conditionGrade]?.type" size="small">
                    {{ CONDITION_GRADE[row.conditionGrade]?.label }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="inStockCount" label="在库" width="60" />
              <el-table-column label="建议" width="76">
                <template #default="{ row }">
                  <el-tag :type="row.suggestMode === 'SINGLE' ? 'warning' : 'primary'" size="small" effect="plain">
                    {{ row.suggestMode === 'SINGLE' ? '高价书' : '聚合' }}
                  </el-tag>
                </template>
              </el-table-column>
            </el-table>
          </el-card>
        </el-col>

        <el-col :span="15">
          <el-card v-if="!selected" shadow="never">
            <el-empty description="从左侧队列选择一个待上架组合" />
          </el-card>
          <el-card v-else shadow="never">
            <template #header>
              <span>{{ selected.title ?? selected.isbn13 }} · {{ CONDITION_GRADE[selected.conditionGrade]?.label }}
                · 在库 {{ selected.inStockCount }} 册 · 参考价 ¥{{ selected.refPrice ?? '-' }}</span>
            </template>

            <el-form label-width="90px">
              <el-form-item label="链接模式">
                <el-radio-group v-model="form.mode">
                  <el-radio-button value="AGGR">聚合（一链接多库存）</el-radio-button>
                  <el-radio-button value="SINGLE">单册（高价书）</el-radio-button>
                </el-radio-group>
              </el-form-item>

              <el-form-item v-if="form.mode === 'SINGLE'" label="选择单册">
                <el-radio-group v-model="form.bookItemId">
                  <el-radio v-for="item in singleItems" :key="item.itemCode" :value="item.id" border size="small">
                    {{ item.itemCode }}（{{ item.locationCode ?? '未绑位' }}）
                  </el-radio>
                </el-radio-group>
              </el-form-item>

              <el-form-item label="售价">
                <el-input-number v-model="form.price" :min="0" :step="1" :precision="2" />
                <span class="hint">缺省取参考价</span>
              </el-form-item>

              <el-form-item label="标题模板">
                <el-input v-model="form.titleTemplate" placeholder="{title} {grade} 二手正版" />
                <div class="preview">预览：{{ titlePreview }}</div>
              </el-form-item>

              <el-form-item label="图片">
                <el-button disabled>上传/AI 处理（T3.2 交付）</el-button>
              </el-form-item>

              <el-form-item label="发布渠道">
                <el-checkbox-group v-model="form.channels">
                  <el-checkbox v-for="(item, code) in CHANNEL" :key="code" :value="code" :disabled="code === 'DZY_RPA' || code === 'ZZ_RPA'">
                    {{ item.label }}
                  </el-checkbox>
                </el-checkbox-group>
              </el-form-item>

              <el-form-item>
                <el-button type="primary" size="large" :loading="publishing" @click="doPublish">
                  发布上架{{ form.mode === 'AGGR' ? `（自动带 qty=${selected.inStockCount}）` : '' }}
                </el-button>
              </el-form-item>
            </el-form>
          </el-card>
        </el-col>
      </el-row>
    </el-tab-pane>

    <el-tab-pane label="发布记录" name="listings">
      <div class="toolbar">
        <el-select v-model="listingQuery.channel" placeholder="全部渠道" clearable style="width: 140px" @change="loadListings">
          <el-option v-for="(item, code) in CHANNEL" :key="code" :label="item.label" :value="code" />
        </el-select>
        <el-select v-model="listingQuery.status" placeholder="全部状态" clearable style="width: 140px" @change="loadListings">
          <el-option v-for="(item, code) in LISTING_STATUS" :key="code" :label="item.label" :value="code" />
        </el-select>
        <el-select v-model="listingQuery.mode" placeholder="全部模式" clearable style="width: 120px" @change="loadListings">
          <el-option label="聚合" value="AGGR" />
          <el-option label="单册" value="SINGLE" />
        </el-select>
        <el-button @click="loadListings">查询</el-button>
      </div>
      <el-table :data="listings" border>
        <el-table-column label="渠道" width="100">
          <template #default="{ row }">{{ CHANNEL[row.channel]?.label ?? row.channel }}</template>
        </el-table-column>
        <el-table-column prop="title" label="标题" show-overflow-tooltip />
        <el-table-column label="模式" width="70">
          <template #default="{ row }">{{ row.mode === 'AGGR' ? '聚合' : '单册' }}</template>
        </el-table-column>
        <el-table-column prop="price" label="售价" width="80" />
        <el-table-column prop="qty" label="可售数" width="80" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="LISTING_STATUS[row.status]?.type" size="small">
              {{ LISTING_STATUS[row.status]?.label ?? row.status }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="channelItemId" label="平台商品ID" width="200" show-overflow-tooltip />
        <el-table-column prop="syncedAt" label="同步时间" width="170" />
        <el-table-column label="操作" width="80">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 'ON_SALE' || row.status === 'SOLD_OUT'"
              link
              type="danger"
              @click="handleOffShelf(row)"
            >下架</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        v-model:current-page="listingQuery.current"
        :page-size="listingQuery.size"
        :total="listingTotal"
        layout="total, prev, pager, next"
        class="pager"
        @current-change="loadListings"
      />
    </el-tab-pane>

    <el-tab-pane label="补货记录" name="replenish">
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="重复入库不进待上架队列，由系统自动向已有链接补货（当前展示 Mock 渠道留痕，真实渠道接入后替换为同步日志）"
        class="mb"
      />
      <el-table :data="calls" border>
        <el-table-column label="渠道" width="110">
          <template #default="{ row }">{{ CHANNEL[row.channel]?.label ?? row.channel }}</template>
        </el-table-column>
        <el-table-column prop="channelItemId" label="平台商品ID" width="240" />
        <el-table-column label="同步后可售数" width="120">
          <template #default="{ row }">{{ row.detail }}</template>
        </el-table-column>
        <el-table-column prop="at" label="时间" />
      </el-table>
    </el-tab-pane>
  </el-tabs>
</template>

<style scoped>
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.toolbar {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
}
.pager {
  margin-top: 12px;
  justify-content: flex-end;
}
.hint {
  margin-left: 12px;
  color: #909399;
  font-size: 12px;
}
.preview {
  color: #67c23a;
  font-size: 13px;
  margin-top: 4px;
}
.mb {
  margin-bottom: 12px;
}
</style>
