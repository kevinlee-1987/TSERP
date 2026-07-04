<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { pageOrders, pullNow, shipOrder, type OrderVO } from '@/api/order'
import { CHANNEL, CONDITION_GRADE } from '@/utils/enums'

const ORDER_STATUS: Record<string, { label: string; type?: 'success' | 'warning' | 'danger' | 'info' | 'primary' }> = {
  WAIT_PAY: { label: '待付款', type: 'info' },
  WAIT_SHIP: { label: '待发货', type: 'warning' },
  SHIPPED: { label: '已发货', type: 'primary' },
  FINISHED: { label: '已完成', type: 'success' },
  REFUNDING: { label: '退款/异常', type: 'danger' },
  CLOSED: { label: '已关闭', type: 'info' },
}

const orders = ref<OrderVO[]>([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ current: 1, size: 20, channel: '', status: '' })

async function load() {
  loading.value = true
  try {
    const page = await pageOrders({
      ...query,
      channel: query.channel || undefined,
      status: query.status || undefined,
    })
    orders.value = page.records
    total.value = page.total
  } finally {
    loading.value = false
  }
}

async function handlePull() {
  const { ingested } = await pullNow()
  ElMessage.success(`本次拉取入库 ${ingested} 单`)
  await load()
}

// ---- 发货（V1 手录单号+称重）----
const shipDialog = ref(false)
const shipping = ref(false)
const shipTarget = ref<OrderVO | null>(null)
const shipForm = reactive({ carrier: '中通', trackingNo: '', weight: undefined as number | undefined, shipCost: undefined as number | undefined, packCost: undefined as number | undefined })

function openShip(row: OrderVO) {
  shipTarget.value = row
  Object.assign(shipForm, { carrier: '中通', trackingNo: '', weight: undefined, shipCost: undefined, packCost: undefined })
  shipDialog.value = true
}

async function doShip() {
  if (!shipTarget.value) return
  if (!shipForm.trackingNo) {
    ElMessage.warning('请录入运单号')
    return
  }
  shipping.value = true
  try {
    await shipOrder(shipTarget.value.id, { ...shipForm })
    ElMessage.success('已发货并回传渠道')
    shipDialog.value = false
    await load()
  } finally {
    shipping.value = false
  }
}

onMounted(load)
</script>

<template>
  <div>
    <div class="toolbar">
      <el-select v-model="query.channel" placeholder="全部渠道" clearable style="width: 140px" @change="load">
        <el-option v-for="(item, code) in CHANNEL" :key="code" :label="item.label" :value="code" />
      </el-select>
      <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 140px" @change="load">
        <el-option v-for="(item, code) in ORDER_STATUS" :key="code" :label="item.label" :value="code" />
      </el-select>
      <el-button @click="load">查询</el-button>
      <el-button type="primary" @click="handlePull">立即拉单</el-button>
    </div>

    <el-table v-loading="loading" :data="orders" border row-key="id">
      <el-table-column type="expand">
        <template #default="{ row }">
          <el-table :data="row.items" size="small" class="inner-table">
            <el-table-column prop="itemCode" label="图书码" width="180" />
            <el-table-column prop="title" label="书名" />
            <el-table-column label="品相" width="90">
              <template #default="{ row: item }">
                {{ CONDITION_GRADE[item.conditionGrade]?.label ?? item.conditionGrade ?? '-' }}
              </template>
            </el-table-column>
            <el-table-column prop="price" label="成交价" width="100" />
          </el-table>
          <el-alert
            v-if="!row.items.length"
            type="error"
            :closable="false"
            title="超卖异常单：出单时无可锁定库存，待人工处理"
            class="inner-alert"
          />
        </template>
      </el-table-column>
      <el-table-column prop="channelOrderNo" label="渠道单号" width="180" />
      <el-table-column label="渠道" width="100">
        <template #default="{ row }">{{ CHANNEL[row.channel]?.label ?? row.channel }}</template>
      </el-table-column>
      <el-table-column prop="buyerNick" label="买家" width="120" />
      <el-table-column prop="amount" label="金额" width="90" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="ORDER_STATUS[row.status]?.type" size="small">
            {{ ORDER_STATUS[row.status]?.label ?? row.status }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="paidAt" label="付款时间" width="170" />
      <el-table-column prop="createdAt" label="入库时间" width="170" />
      <el-table-column label="操作" width="90">
        <template #default="{ row }">
          <el-button v-if="row.status === 'WAIT_SHIP'" link type="primary" @click="openShip(row)">发货</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="shipDialog" :title="`发货 · ${shipTarget?.channelOrderNo ?? ''}`" width="440px">
      <el-form label-width="80px">
        <el-form-item label="快递公司"><el-input v-model="shipForm.carrier" /></el-form-item>
        <el-form-item label="运单号"><el-input v-model="shipForm.trackingNo" placeholder="扫描/手录" /></el-form-item>
        <el-form-item label="称重(kg)"><el-input-number v-model="shipForm.weight" :min="0" :precision="3" :step="0.1" /></el-form-item>
        <el-form-item label="快递费"><el-input-number v-model="shipForm.shipCost" :min="0" :precision="2" /></el-form-item>
        <el-form-item label="包材费"><el-input-number v-model="shipForm.packCost" :min="0" :precision="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="shipDialog = false">取消</el-button>
        <el-button type="primary" :loading="shipping" @click="doShip">确认发货</el-button>
      </template>
    </el-dialog>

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
.inner-table {
  margin: 8px 24px;
  width: auto;
}
.inner-alert {
  margin: 8px 24px;
  width: auto;
}
</style>
