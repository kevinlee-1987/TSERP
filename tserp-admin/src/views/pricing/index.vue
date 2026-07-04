<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listRules, recalc, saveRule, toggleRule, type PricingRule } from '@/api/pricing'
import { CONDITION_GRADE } from '@/utils/enums'

const rules = ref<PricingRule[]>([])
const loading = ref(false)
const dialogVisible = ref(false)
const saving = ref(false)
const recalcLoading = ref(false)

/** 品相系数行编辑模型（固定枚举顺序） */
const GRADES = Object.keys(CONDITION_GRADE)

const emptyForm = (): PricingRule => ({
  scope: 'global',
  scopeValue: '',
  gradeFactors: { NEW: 1.2, P10: 1.1, P9: 1.0, P8: 0.85, P7: 0.7, P6: 0.5 },
  buyFactor: 0.3,
  floorPrice: 3,
  rareOnsaleThreshold: 5,
  enabled: true,
})

const form = reactive<PricingRule>(emptyForm())

async function load() {
  loading.value = true
  try {
    rules.value = await listRules()
  } finally {
    loading.value = false
  }
}

function openCreate() {
  Object.assign(form, emptyForm(), { id: undefined })
  dialogVisible.value = true
}

function openEdit(row: PricingRule) {
  Object.assign(form, JSON.parse(JSON.stringify(row)))
  dialogVisible.value = true
}

async function handleSave() {
  if (form.scope === 'isbn' && !form.scopeValue) {
    ElMessage.warning('ISBN 级规则需填写 ISBN')
    return
  }
  saving.value = true
  try {
    await saveRule(form)
    ElMessage.success('已保存，建议执行「批量重算」使新规则生效到在库册')
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function handleToggle(row: PricingRule) {
  await toggleRule(row.id!, !row.enabled)
  await load()
}

async function handleRecalc() {
  await ElMessageBox.confirm('按当前启用规则重算全部待上架/在库册的参考价？', '批量重算', {
    type: 'warning',
  })
  recalcLoading.value = true
  try {
    const { affected } = await recalc()
    ElMessage.success(`重算完成，影响 ${affected} 册`)
  } finally {
    recalcLoading.value = false
  }
}

onMounted(load)
</script>

<template>
  <div>
    <div class="toolbar">
      <el-button type="primary" @click="openCreate">新增规则</el-button>
      <el-button type="warning" :loading="recalcLoading" @click="handleRecalc">批量重算参考价</el-button>
    </div>

    <el-table v-loading="loading" :data="rules" border>
      <el-table-column label="作用域" width="140">
        <template #default="{ row }">
          <el-tag v-if="row.scope === 'global'">全局</el-tag>
          <el-tag v-else-if="row.scope === 'isbn'" type="warning">ISBN: {{ row.scopeValue }}</el-tag>
          <el-tag v-else type="info">类目: {{ row.scopeValue }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="品相系数">
        <template #default="{ row }">
          <el-tag
            v-for="grade in GRADES.filter((g) => row.gradeFactors[g] != null)"
            :key="grade"
            class="grade-tag"
            :type="CONDITION_GRADE[grade]?.type"
            effect="plain"
          >
            {{ CONDITION_GRADE[grade]?.label }} ×{{ row.gradeFactors[grade] }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="buyFactor" label="收购系数" width="90" />
      <el-table-column prop="floorPrice" label="保底价" width="80" />
      <el-table-column prop="rareOnsaleThreshold" label="稀缺阈值" width="90" />
      <el-table-column label="启用" width="80">
        <template #default="{ row }">
          <el-switch :model-value="row.enabled" @change="handleToggle(row)" />
        </template>
      </el-table-column>
      <el-table-column label="操作" width="90">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑规则' : '新增规则'" width="560px">
      <el-form label-width="100px">
        <el-form-item label="作用域">
          <el-radio-group v-model="form.scope">
            <el-radio-button value="global">全局</el-radio-button>
            <el-radio-button value="isbn">单书 ISBN</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="form.scope === 'isbn'" label="ISBN">
          <el-input v-model="form.scopeValue" placeholder="9787020002207" />
        </el-form-item>
        <el-form-item label="品相系数">
          <div class="factor-rows">
            <div v-for="grade in GRADES" :key="grade" class="factor-row">
              <span class="factor-label">{{ CONDITION_GRADE[grade]?.label }}</span>
              <el-input-number
                v-model="form.gradeFactors[grade]"
                :min="0"
                :max="5"
                :step="0.05"
                :precision="2"
                size="small"
              />
            </div>
          </div>
        </el-form-item>
        <el-form-item label="收购系数">
          <el-input-number v-model="form.buyFactor" :min="0.01" :max="1" :step="0.05" :precision="2" />
          <span class="hint">建议收购价 = 参考价 × 该系数</span>
        </el-form-item>
        <el-form-item label="保底价">
          <el-input-number v-model="form.floorPrice" :min="0" :step="0.5" :precision="2" />
          <span class="hint">计算价 ≤ 保底价时提示「不收」</span>
        </el-form-item>
        <el-form-item label="稀缺阈值">
          <el-input-number v-model="form.rareOnsaleThreshold" :min="0" :max="100" />
          <span class="hint">孔网在售数低于该值判定高价书</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.toolbar {
  margin-bottom: 12px;
}
.grade-tag {
  margin-right: 6px;
}
.factor-rows {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px 24px;
  width: 100%;
}
.factor-row {
  display: flex;
  align-items: center;
  gap: 8px;
}
.factor-label {
  width: 76px;
  text-align: right;
  color: #606266;
  font-size: 13px;
}
.hint {
  margin-left: 12px;
  color: #909399;
  font-size: 12px;
}
</style>
