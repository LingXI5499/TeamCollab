<template>
  <div class="order-page">
    <header class="page-head">
      <div>
        <h1>订单管理</h1>
        <p class="sub">跨租户订单、支付状态与金额；待支付订单可在详情中关闭。</p>
      </div>
      <div class="head-actions">
        <span class="total"><b class="fig">{{ total }}</b> 笔订单</span>
        <el-button :loading="loading" @click="load">刷新</el-button>
      </div>
    </header>

    <section class="panel">
      <div class="toolbar">
        <el-select
          v-model="query.tenantId"
          placeholder="全部租户"
          clearable
          filterable
          style="width: 190px"
          @change="reload"
        >
          <el-option v-for="t in tenantOptions" :key="t.id" :label="t.tenantName" :value="t.id" />
        </el-select>
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 128px" @change="reload">
          <el-option label="待支付" value="PENDING" />
          <el-option label="已支付" value="PAID" />
          <el-option label="已生效" value="EFFECTIVE" />
          <el-option label="已关闭" value="CLOSED" />
          <el-option label="已退款" value="REFUNDED" />
        </el-select>
        <el-select v-model="query.orderType" placeholder="全部类型" clearable style="width: 120px" @change="reload">
          <el-option label="新购" value="NEW" />
          <el-option label="续费" value="RENEW" />
          <el-option label="扩席" value="SEAT_EXPAND" />
        </el-select>
        <el-button @click="reload">查询</el-button>
        <span class="toolbar-note">按创建时间倒序</span>
      </div>

      <AppTable
        :data="rows"
        :total="total"
        v-model:page="page"
        v-model:size="size"
        :loading="loading"
        @update:page="load"
        @update:size="load"
      >
        <el-table-column label="订单号" min-width="184">
          <template #default="{ row }">
            <span class="mono order-no">{{ row.orderNo }}</span>
            <span class="order-time">{{ timeText(row.createTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="租户" min-width="104">
          <template #default="{ row }">
            <span class="tenant-name">{{ tenantName(row.tenantId) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="56">
          <template #default="{ row }">{{ orderTypeLabel(row.orderType) }}</template>
        </el-table-column>
        <el-table-column label="套餐 / 周期" min-width="150">
          <template #default="{ row }">
            <span class="plan-code">{{ row.planCode }}</span>
            <span class="plan-meta">{{ row.billingMonths }} 个月 · {{ row.seatCount }} 席</span>
          </template>
        </el-table-column>
        <el-table-column label="应付" width="108" align="right">
          <template #default="{ row }">
            <span class="amount">¥{{ money(row.payableAmount) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="88">
          <template #default="{ row }">
            <el-tag size="small" :type="orderStatus(row.status).type">
              {{ orderStatus(row.status).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="70" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
          </template>
        </el-table-column>
      </AppTable>
    </section>

    <OrderDetailDrawer
      v-model="detailVisible"
      :order="detail"
      :tenant-name="detail ? tenantName(detail.tenantId) : ''"
      :can-close="canClose"
      :closing="closing"
      @close-order="closeOrder"
    />
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import AppTable from '@/components/AppTable.vue'
import OrderDetailDrawer from '@/components/OrderDetailDrawer.vue'
import { usePermissionStore } from '@/stores/permission'
import { platformApi, platformOpsApi, type PlatformTenantVO } from '@/api/platform'
import type { OrderVO } from '@/types/billing'
import { HttpError } from '@/api/http'
import { money, orderStatus, orderTypeLabel } from '@/utils/billingDict'

/**
 * 平台订单管理：跨租户查单、看金额口径、关闭未支付单。
 * 不恢复退款、发票、对账等旧商业模块，这里只做订单主链路。
 */
const loading = ref(false)
const permission = usePermissionStore()
// 平台客服只有查单权限，关单按钮只对超管展示；真正的拦截仍在后端
const canClose = computed(() => permission.hasPerm('platform:order:manage'))
const rows = ref<OrderVO[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const query = reactive<{ tenantId?: string; status?: string; orderType?: string }>({})
const tenantOptions = ref<PlatformTenantVO[]>([])
const tenantMap = ref<Record<string, string>>({})

const detailVisible = ref(false)
const detail = ref<OrderVO | null>(null)
const closing = ref(false)

async function load() {
  loading.value = true
  try {
    const result = await platformApi.orders({
      tenantId: query.tenantId || undefined,
      status: query.status || undefined,
      orderType: query.orderType || undefined,
      page: page.value,
      size: size.value
    })
    rows.value = result.items
    total.value = result.total
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    loading.value = false
  }
}

async function loadTenants() {
  try {
    const result = await platformOpsApi.tenants({ page: 1, size: 100 })
    tenantOptions.value = result.items
    tenantMap.value = Object.fromEntries(result.items.map((item) => [item.id, item.tenantName]))
  } catch {
    // 租户名称失败不影响查单，表格回退显示租户 ID
  }
}

function reload() {
  page.value = 1
  void load()
}

function tenantName(id?: string) {
  if (!id) return '-'
  return tenantMap.value[id] || `租户 #${id}`
}

function openDetail(row: OrderVO) {
  detail.value = row
  detailVisible.value = true
}

async function closeOrder(order: OrderVO) {
  try {
    await ElMessageBox.confirm(
      `关闭订单 ${order.orderNo}？关闭后不可恢复，已锁定的优惠券会释放。`,
      '关闭订单',
      { type: 'warning', confirmButtonText: '关闭订单', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  closing.value = true
  try {
    await platformApi.closeOrder(order.id)
    ElMessage.success('订单已关闭')
    detailVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    closing.value = false
  }
}

function timeText(value?: string) {
  return value ? value.replace('T', ' ').slice(0, 16) : '-'
}

onMounted(() => {
  void loadTenants()
  void load()
})
</script>

<style scoped>
.order-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
}
.page-head h1 {
  margin: 0;
  color: var(--tc-text);
  font-size: 26px;
  font-weight: 600;
  letter-spacing: -0.02em;
}
.sub {
  margin: 7px 0 0;
  color: var(--tc-text-secondary);
  font-size: 13px;
}
.head-actions {
  display: flex;
  align-items: center;
  gap: 12px;
  padding-top: 2px;
}
.total {
  color: var(--tc-text-muted);
  font-size: 12px;
}
.total b {
  margin-right: 3px;
  color: var(--tc-text);
  font-size: 16px;
  font-weight: 600;
}
.panel {
  padding: 0 18px 16px;
  border: 1px solid var(--tc-border);
  border-radius: var(--tc-radius);
  background: var(--tc-surface);
}
.toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 14px 0;
  border-bottom: 1px solid var(--tc-border);
}
.toolbar-note {
  margin-left: auto;
  color: var(--tc-text-muted);
  font-size: 11.5px;
}
.mono {
  font-family: var(--tc-font-figure);
  font-size: 12px;
}
.order-no {
  display: block;
  color: var(--tc-text);
  font-weight: 500;
}
.order-time {
  display: block;
  margin-top: 3px;
  color: var(--tc-text-muted);
  font-size: 11px;
  font-weight: 400;
}
.tenant-name {
  color: var(--tc-text);
  font-size: 12.5px;
}
.plan-code {
  display: block;
  color: var(--tc-text);
  font-size: 12px;
  font-weight: 500;
}
.plan-meta {
  display: block;
  margin-top: 2px;
  color: var(--tc-text-muted);
  font-size: 11px;
}
.amount {
  color: var(--tc-text);
  font-family: var(--tc-font-figure);
  font-size: 12.5px;
  font-weight: 600;
}
</style>

