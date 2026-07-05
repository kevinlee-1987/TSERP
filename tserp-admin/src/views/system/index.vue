<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  listShops,
  markAllRead,
  markRead,
  pageLogs,
  pageMessages,
  saveShop,
  tokenRefresh,
  type OperationLog,
  type ShopRow,
  type SysMessage,
} from '@/api/system'
import { CHANNEL } from '@/utils/enums'

const activeTab = ref('shop')

// ---- 店铺授权 ----
const shops = ref<ShopRow[]>([])
const shopDialog = ref(false)
const shopForm = reactive({ id: 0, shopName: '', appKey: '', appSecret: '', enabled: true })

async function loadShops() {
  shops.value = await listShops()
}

function openShop(row: ShopRow) {
  Object.assign(shopForm, { id: row.id, shopName: row.shopName, appKey: '', appSecret: '', enabled: row.enabled })
  shopDialog.value = true
}

async function doSaveShop() {
  await saveShop(shopForm.id, {
    appKey: shopForm.appKey || undefined,
    appSecret: shopForm.appSecret || undefined,
    enabled: shopForm.enabled,
  })
  ElMessage.success('已保存（secret 加密存储）')
  shopDialog.value = false
  await loadShops()
}

async function doTokenRefresh() {
  const { refreshed } = await tokenRefresh()
  ElMessage.success(`已刷新 ${refreshed} 个到期店铺`)
  await loadShops()
}

function expireType(at?: string) {
  if (!at) return 'info'
  const days = (new Date(at).getTime() - Date.now()) / 86400000
  return days < 0 ? 'danger' : days < 3 ? 'warning' : 'success'
}

// ---- 消息中心 ----
const messages = ref<SysMessage[]>([])
const msgTotal = ref(0)
const msgQuery = reactive({ current: 1, size: 20, unreadOnly: false })

async function loadMessages() {
  const page = await pageMessages({ ...msgQuery, unreadOnly: msgQuery.unreadOnly || undefined })
  messages.value = page.records
  msgTotal.value = page.total
}

async function readOne(row: SysMessage) {
  await markRead(row.id)
  await loadMessages()
}

async function readAll() {
  await markAllRead()
  ElMessage.success('已全部标记已读')
  await loadMessages()
}

// ---- 操作日志 ----
const logs = ref<OperationLog[]>([])
const logTotal = ref(0)
const logQuery = reactive({ current: 1, size: 20, module: '' })

async function loadLogs() {
  const page = await pageLogs({ ...logQuery, module: logQuery.module || undefined })
  logs.value = page.records
  logTotal.value = page.total
}

onMounted(async () => {
  await Promise.all([loadShops(), loadMessages(), loadLogs()])
})
</script>

<template>
  <el-tabs v-model="activeTab">
    <el-tab-pane label="店铺授权" name="shop">
      <div class="toolbar">
        <el-button type="primary" @click="doTokenRefresh">刷新到期 Token</el-button>
        <span class="hint">到期前3天凌晨4点自动刷新；OAuth 授权跳转随真实平台应用接入</span>
      </div>
      <el-row :gutter="16">
        <el-col v-for="shop in shops" :key="shop.id" :span="6">
          <el-card shadow="hover" class="shop-card">
            <div class="shop-head">
              <span class="shop-channel">{{ CHANNEL[shop.channel]?.label ?? shop.channel }}</span>
              <el-tag :type="shop.enabled ? 'success' : 'info'" size="small">
                {{ shop.enabled ? '启用' : '停用' }}
              </el-tag>
            </div>
            <p class="shop-name">{{ shop.shopName }}</p>
            <p class="muted">AppKey: {{ shop.appKeyMasked ?? '未配置' }}</p>
            <p class="muted">Secret: {{ shop.hasSecret ? '已配置(加密)' : '未配置' }}</p>
            <p class="muted">
              Token 到期:
              <el-tag :type="expireType(shop.tokenExpireAt)" size="small" effect="plain">
                {{ shop.tokenExpireAt?.slice(0, 10) ?? '未授权' }}
              </el-tag>
            </p>
            <div class="shop-actions">
              <el-button size="small" @click="openShop(shop)">配置</el-button>
              <el-button size="small" type="primary" disabled>OAuth 授权（待平台应用）</el-button>
            </div>
          </el-card>
        </el-col>
      </el-row>
    </el-tab-pane>

    <el-tab-pane label="消息中心" name="message">
      <div class="toolbar">
        <el-switch v-model="msgQuery.unreadOnly" active-text="仅看未读" @change="loadMessages" />
        <el-button @click="readAll">全部已读</el-button>
      </div>
      <el-table :data="messages" border>
        <el-table-column label="级别" width="80">
          <template #default="{ row }">
            <el-tag :type="row.level === 'ERROR' ? 'danger' : row.level === 'WARN' ? 'warning' : 'info'" size="small">
              {{ row.level }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="title" label="标题" width="220" />
        <el-table-column prop="detail" label="详情" show-overflow-tooltip />
        <el-table-column prop="createdAt" label="时间" width="170" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-button v-if="row.readFlag === 0" link type="primary" @click="readOne(row)">标记已读</el-button>
            <span v-else class="muted">已读</span>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        v-model:current-page="msgQuery.current"
        :page-size="msgQuery.size"
        :total="msgTotal"
        layout="total, prev, pager, next"
        class="pager"
        @current-change="loadMessages"
      />
    </el-tab-pane>

    <el-tab-pane label="操作日志" name="log">
      <div class="toolbar">
        <el-select v-model="logQuery.module" placeholder="全部模块" clearable style="width: 140px" @change="loadLogs">
          <el-option label="商品" value="product" />
          <el-option label="订单" value="oms" />
          <el-option label="采购财务" value="finance" />
        </el-select>
        <el-button @click="loadLogs">查询</el-button>
      </div>
      <el-table :data="logs" border>
        <el-table-column prop="module" label="模块" width="100" />
        <el-table-column prop="action" label="动作" width="120" />
        <el-table-column prop="detail" label="详情" show-overflow-tooltip />
        <el-table-column prop="userId" label="操作人ID" width="90" />
        <el-table-column prop="createdAt" label="时间" width="170" />
      </el-table>
      <el-pagination
        v-model:current-page="logQuery.current"
        :page-size="logQuery.size"
        :total="logTotal"
        layout="total, prev, pager, next"
        class="pager"
        @current-change="loadLogs"
      />
    </el-tab-pane>
  </el-tabs>

  <el-dialog v-model="shopDialog" :title="`配置授权 · ${shopForm.shopName}`" width="440px">
    <el-form label-width="90px">
      <el-form-item label="AppKey"><el-input v-model="shopForm.appKey" placeholder="留空则不修改" /></el-form-item>
      <el-form-item label="AppSecret">
        <el-input v-model="shopForm.appSecret" type="password" show-password placeholder="留空则不修改，保存后加密存储" />
      </el-form-item>
      <el-form-item label="启用"><el-switch v-model="shopForm.enabled" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="shopDialog = false">取消</el-button>
      <el-button type="primary" @click="doSaveShop">保存</el-button>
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
.hint {
  color: #909399;
  font-size: 12px;
}
.pager {
  margin-top: 12px;
  justify-content: flex-end;
}
.shop-card {
  margin-bottom: 16px;
}
.shop-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.shop-channel {
  font-size: 16px;
  font-weight: 600;
}
.shop-name {
  margin: 8px 0 4px;
  font-size: 13px;
}
.muted {
  color: #909399;
  font-size: 12px;
  margin: 4px 0;
}
.shop-actions {
  margin-top: 10px;
  display: flex;
  gap: 8px;
}
</style>
