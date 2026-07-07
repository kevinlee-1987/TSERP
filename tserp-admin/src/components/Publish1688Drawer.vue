<script setup lang="ts">
import { ref, reactive, computed, watch } from 'vue'
import { ElMessage } from 'element-plus'
import {
  searchCategories1688,
  getPublishForm1688,
  publish1688,
  type Publish1688Form,
  type Publish1688Schema,
  type CategoryHit,
} from '@/api/channel1688'

const props = defineProps<{
  modelValue: boolean
  isbn13: string
  mode: string
  grade?: string
  bookItemId?: number
}>()
const emit = defineEmits<{ 'update:modelValue': [boolean]; published: [] }>()

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
})

const loading = ref(false)
const publishing = ref(false)
const form = reactive<Publish1688Form>({})
const schema = ref<Publish1688Schema | null>(null)
// catProp 编辑模型：每属性存基础值（枚举=value，文本=string）
const catPropModel = reactive<Record<string, unknown>>({})
const result = ref<{ ok: boolean; msg: string; offerId?: string } | null>(null)

// 类目选择
const catKeyword = ref('')
const catHits = ref<CategoryHit[]>([])
const catSearching = ref(false)

async function load(catId?: number) {
  loading.value = true
  result.value = null
  try {
    const { form: f, schema: s } = await getPublishForm1688({
      isbn13: props.isbn13,
      mode: props.mode,
      grade: props.grade,
      bookItemId: props.bookItemId,
      catId,
    })
    Object.assign(form, f)
    schema.value = s
    // 初始化 catProp 编辑模型
    Object.keys(catPropModel).forEach((k) => delete catPropModel[k])
    for (const meta of s.catProps || []) {
      const cur = (f.catProp || {})[meta.name] as any
      catPropModel[meta.name] = cur && typeof cur === 'object' ? cur.value : cur
    }
  } catch (e: any) {
    ElMessage.error(e?.message || '预填失败')
  } finally {
    loading.value = false
  }
}

watch(
  () => visible.value,
  (v) => {
    if (v && props.isbn13) {
      catKeyword.value = ''
      catHits.value = []
      load()
    }
  },
)

async function searchCat() {
  if (!catKeyword.value.trim()) return
  catSearching.value = true
  try {
    catHits.value = (await searchCategories1688(catKeyword.value.trim())).filter((c) => c.isLeaf)
  } catch (e: any) {
    ElMessage.error(e?.message || '搜索失败')
  } finally {
    catSearching.value = false
  }
}

function pickCat(c: CategoryHit) {
  catHits.value = []
  catKeyword.value = ''
  load(c.categoryId) // 换类目 → 重新预填属性
}

function buildCatProp(): Record<string, unknown> {
  const out: Record<string, unknown> = {}
  for (const meta of schema.value?.catProps || []) {
    const v = catPropModel[meta.name]
    if (v === undefined || v === null || v === '') continue
    if (meta.options && meta.options.length) {
      const opt = meta.options.find((o) => String(o.value) === String(v))
      out[meta.name] = { value: v, text: opt?.text ?? '' }
    } else {
      out[meta.name] = v
    }
  }
  return out
}

async function doPublish() {
  if (!form.categoryId) return ElMessage.warning('请先选类目')
  if (!form.price) return ElMessage.warning('请填售价')
  if (!form.sendAddressId) return ElMessage.warning('请选发货地址')
  publishing.value = true
  result.value = null
  try {
    const r = await publish1688({
      isbn13: props.isbn13,
      mode: props.mode,
      grade: props.grade,
      bookItemId: props.bookItemId,
      form: { ...form, catProp: buildCatProp() },
    })
    if (r.success) {
      result.value = { ok: true, msg: '发布成功', offerId: r.channelItemId }
      emit('published')
    } else {
      result.value = { ok: false, msg: r.failReason || '发布失败' }
    }
  } catch (e: any) {
    result.value = { ok: false, msg: e?.message || '发布失败' }
  } finally {
    publishing.value = false
  }
}
</script>

<template>
  <el-drawer v-model="visible" title="发布到 1688" size="620px" :close-on-click-modal="false">
    <div v-loading="loading" class="pub1688">
      <!-- 类目 -->
      <div class="sec-title">商品类目</div>
      <div class="cat-row">
        <el-input
          v-model="catKeyword"
          placeholder="搜索叶子类目（如 旧书/文学小说/教材）"
          clearable
          @keyup.enter="searchCat"
        >
          <template #append><el-button :loading="catSearching" @click="searchCat">搜索</el-button></template>
        </el-input>
      </div>
      <div v-if="catHits.length" class="cat-hits">
        <div v-for="c in catHits" :key="c.categoryId" class="cat-hit" @click="pickCat(c)">
          {{ c.name }} <span class="muted">（{{ c.categoryId }}）</span>
        </div>
      </div>
      <div v-if="form.categoryId" class="cat-cur">当前类目：<b>{{ form.categoryId }}</b>（{{ schema?.catProps?.length ?? 0 }} 个属性）</div>

      <el-form label-width="88px" label-position="right" style="margin-top: 12px">
        <!-- 基本信息 -->
        <div class="sec-title">基本信息</div>
        <el-form-item label="商品标题"><el-input v-model="form.title" maxlength="60" show-word-limit /></el-form-item>

        <!-- 类目属性 -->
        <div class="sec-title">类目属性</div>
        <el-form-item v-for="meta in schema?.catProps || []" :key="meta.name" :label="meta.label">
          <template #label>
            <span>{{ meta.label }}<span v-if="meta.required" class="req">*</span></span>
          </template>
          <el-select
            v-if="meta.options && meta.options.length"
            v-model="catPropModel[meta.name]"
            clearable
            filterable
            placeholder="选择"
            style="width: 100%"
          >
            <el-option v-for="o in meta.options" :key="String(o.value)" :label="o.text" :value="o.value" />
          </el-select>
          <el-input v-else v-model="catPropModel[meta.name] as string" placeholder="填写" />
        </el-form-item>

        <!-- 价格库存 -->
        <div class="sec-title">价格 / 库存</div>
        <el-form-item label="售价(元)"><el-input-number v-model="form.price" :min="0" :precision="2" /></el-form-item>
        <el-form-item label="可售数"><el-input-number v-model="form.qty" :min="0" /></el-form-item>

        <!-- 物流 -->
        <div class="sec-title">物流</div>
        <el-form-item label="发货地址">
          <el-select v-model="form.sendAddressId" placeholder="选择发货地址" style="width: 100%">
            <el-option
              v-for="a in schema?.sendAddresses || []"
              :key="a.value"
              :label="a.text"
              :value="a.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="件重尺">
          <div class="dims">
            <el-input-number v-model="form.lengthCm" :min="1" controls-position="right" /> <span>长</span>
            <el-input-number v-model="form.widthCm" :min="1" controls-position="right" /> <span>宽</span>
            <el-input-number v-model="form.heightCm" :min="1" controls-position="right" /> <span>高(cm)</span>
            <el-input-number v-model="form.weightG" :min="1" controls-position="right" /> <span>重(g)</span>
          </div>
        </el-form-item>

        <!-- 图片 -->
        <div class="sec-title">主图</div>
        <el-form-item label="图片">
          <div class="imgs">
            <el-image
              v-for="(u, i) in form.images || []"
              :key="i"
              :src="u"
              fit="cover"
              style="width: 72px; height: 72px; border-radius: 6px; margin-right: 8px"
            />
            <span v-if="!(form.images && form.images.length)" class="muted">无图（SINGLE 取实拍 / AGGR 取标准封面）</span>
          </div>
        </el-form-item>
      </el-form>

      <el-alert
        v-if="result"
        :type="result.ok ? 'success' : 'error'"
        :closable="false"
        style="margin: 12px 0"
      >
        {{ result.msg }}
        <a
          v-if="result.offerId"
          :href="`https://detail.1688.com/offer/${result.offerId}.html`"
          target="_blank"
          style="margin-left: 8px"
        >查看商品 {{ result.offerId }}</a>
      </el-alert>
    </div>

    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="publishing" :disabled="loading" @click="doPublish">发布到 1688</el-button>
    </template>
  </el-drawer>
</template>

<style scoped>
.sec-title {
  font-weight: 600;
  margin: 14px 0 8px;
  padding-left: 8px;
  border-left: 3px solid var(--el-color-primary);
}
.cat-row { margin-bottom: 8px; }
.cat-hits {
  border: 1px solid var(--el-border-color);
  border-radius: 6px;
  max-height: 200px;
  overflow: auto;
}
.cat-hit { padding: 8px 12px; cursor: pointer; }
.cat-hit:hover { background: var(--el-fill-color-light); }
.cat-cur { margin-top: 8px; color: var(--el-text-color-regular); }
.muted { color: var(--el-text-color-secondary); }
.req { color: var(--el-color-danger); margin-left: 2px; }
.dims { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
.dims :deep(.el-input-number) { width: 92px; }
.imgs { display: flex; align-items: center; }
</style>
