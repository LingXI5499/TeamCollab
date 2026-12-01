<template>
  <div class="orders-page">
    <div class="page-head">
      <div>
        <div class="eyebrow">PLATFORM ORDERS</div>
        <h1>订单运营</h1>
        <p>跨租户查看订单；待支付订单可关单并释放锁定的优惠券，已支付订单只能走退款。</p>
      </div>
      <el-button @click="load">刷新</el-button>
    </div>

    <el-card shadow="never">
      <div class="toolbar">
        <el-input v-model="query.tenantId" placeholder="租户 ID" clearable style="width: 140px" @change="reload" />
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 140px" @change="reload">
          <el-option label="待支付" value="PENDING" />
          <el-option label="已生效" value="EFFECTIVE" />
          <el-option label="已退款" value="REFUNDED" />
          <el-option label="已关闭" value="CLOSED" />
        </el-select>
        <el-select v-model="query.orderType" placeholder="全部类型" clearable style="width: 130px" @change="reload">
          <el-option label="新购" value="NEW" />
          <el-option label="续费" value="RENEW" />
          <el-option label="扩席" value="SEAT_EXPAND" />
        </el-select>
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
        <el-table-column label="订单号" min-width="190">
          <template #default="{ row }"><span class="mono">{{ row.orderNo }}</span></template>
        </el-table-column>
        <el-table-column label="租户" width="80">
          <template #default="{ row }">{{ row.tenantId }}</template>
        </el-table-column>
        <el-table-column label="类型" width="80">
          <template #default="{ row }">{{ orderTypeLabel(row.orderType) }}</template>
        </el-table-column>
        <el-table-column label="套餐/周期" min-width="150">
          <template #default="{ row }">
            {{ row.planCode }} · {{ row.billingMonths }}月 · {{ row.seatCount }}席
          </template>
        </el-table-column>
        <el-table-column label="应付" width="110" align="right">
          <template #default="{ row }">¥{{ money(row.payableAmount) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="orderStatus(row.status).type">{{ orderStatus(row.status).label }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" min-width="160">
          <template #default="{ row }">{{ row.createTime?.replace('T', ' ').slice(0, 16) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="130" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="detail = row; detailVisible = true">详情</el-button>
            <el-button v-if="row.status === 'PENDING'" link type="danger" @click="closeOrder(row)">关单</el-button>
          </template>
        </el-table-column>
      </AppTable>
    </el-card>

    <el-drawer v-model="detailVisible" title="订单详情" size="460px">
      <el-descriptions v-if="detail" :column="1" border>
        <el-descriptions-item label="订单号">{{ detail.orderNo }}</el-descriptions-item>
        <el-descriptions-item label="租户">{{ detail.tenantId }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag size="small" :type="orderStatus(detail.status).type">
            {{ orderStatus(detail.status).label }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="套餐">{{ detail.planCode }}（v{{ detail.planVersion }}）</el-descriptions-item>
        <el-descriptions-item label="周期">
          {{ detail.billingMonths }} 个月 / {{ detail.seatCount }} 席（超席 {{ detail.extraSeatCount }}）
        </el-descriptions-item>
        <el-descriptions-item label="小计">¥{{ money(detail.subtotal) }}</el-descriptions-item>
        <el-descriptions-item label="优惠">-¥{{ money(detail.discount + detail.couponAmount) }}</el-descriptions-item>
        <el-descriptions-item label="应付">¥{{ money(detail.payableAmount) }}</el-descriptions-item>
        <el-descriptions-item label="渠道">{{ channelLabel(detail.channel) }}</el-descriptions-item>
        <el-descriptions-item label="服务期">
          {{ detail.periodStart }} ~ {{ detail.periodEnd }}
        </el-descriptions-item>
        <el-descriptions-item label="支付时间">{{ detail.paidTime || '-' }}</el-descriptions-item>
      </el-descriptions>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import AppTable from '@/components/AppTable.vue'
import { platformApi } from '@/api/platform'
import { HttpError } from '@/api/http'
import type { OrderVO } from '@/types/billing'
import { channelLabel, money, orderStatus, orderTypeLabel } from '@/utils/billingDict'

/**
 * 平台订单运营。
 * 只给"关单"这一个写操作：已支付订单的处置走退款工作台，不在订单页做，
 * 否则同一件事两个入口，迟早出现两边状态不一致。
 */
const loading = ref(false)
const rows = ref<Array<OrderVO & { tenantId?: string }>>([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const query = reactive<{ tenantId?: string; status?: string; orderType?: string }>({})

const detailVisible = ref(false)
const detail = ref<(OrderVO & { tenantId?: string }) | null>(null)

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
    rows.value = result.items as Array<OrderVO & { tenantId?: string }>
    total.value = result.total
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    loading.value = false
  }
}

function reload() {
  page.value = 1
  void load()
}

async function closeOrder(row: OrderVO) {
  try {
    await ElMessageBox.confirm(
      `关闭订单 ${row.orderNo}？关闭后该订单不可再支付，锁定的优惠券会释放。`,
      '关闭订单',
      { type: 'warning' }
    )
    await platformApi.closeOrder(row.id)
    ElMessage.success('已关闭')
    await load()
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') {
      ElMessage.error((e as HttpError).message)
    }
  }
}

onMounted(load)
</script>

<style scoped>
.orders-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
}
.eyebrow {
  font-size: 11px;
  letter-spacing: 0.12em;
  color: var(--tc-text-muted);
}
.page-head h1 {
  margin: 4px 0 6px;
  font-size: 20px;
  color: var(--tc-text);
}
.page-head p {
  margin: 0;
  font-size: 13px;
  color: var(--tc-text-secondary);
}
.toolbar {
  display: flex;
  gap: 10px;
  margin-bottom: 12px;
}
.mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
}
</style>
