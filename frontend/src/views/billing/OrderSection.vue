<template>
  <div class="order-section">
    <div class="toolbar">
      <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 150px" @change="reload">
        <el-option label="待支付" value="PENDING" />
        <el-option label="已生效" value="EFFECTIVE" />
        <el-option label="已退款" value="REFUNDED" />
        <el-option label="已关闭" value="CLOSED" />
      </el-select>
      <el-button @click="reload">刷新</el-button>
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
      <el-table-column prop="orderNo" label="订单号" min-width="190">
        <template #default="{ row }">
          <span class="mono">{{ row.orderNo }}</span>
        </template>
      </el-table-column>
      <el-table-column label="类型" width="80">
        <template #default="{ row }">{{ orderTypeLabel(row.orderType) }}</template>
      </el-table-column>
      <el-table-column label="套餐 / 周期" min-width="140">
        <template #default="{ row }">
          {{ row.planCode }} · {{ row.billingMonths }} 个月 · {{ row.seatCount }} 席
        </template>
      </el-table-column>
      <el-table-column label="应付" width="120" align="right">
        <template #default="{ row }">¥{{ money(row.payableAmount) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag size="small" :type="orderStatus(row.status).type">
            {{ orderStatus(row.status).label }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="服务期" min-width="180">
        <template #default="{ row }">{{ row.periodStart }} ~ {{ row.periodEnd }}</template>
      </el-table-column>
      <el-table-column label="操作" width="160" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">详情</el-button>
          <el-button
            v-if="canRefund(row)"
            link
            type="warning"
            @click="openRefund(row)"
          >
            申请退款
          </el-button>
        </template>
      </el-table-column>
    </AppTable>

    <!-- 订单详情 -->
    <el-drawer v-model="detailVisible" title="订单详情" size="480px">
      <el-descriptions v-if="detail" :column="1" border>
        <el-descriptions-item label="订单号">{{ detail.orderNo }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag size="small" :type="orderStatus(detail.status).type">
            {{ orderStatus(detail.status).label }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="套餐">
          {{ detail.planCode }}（v{{ detail.planVersion }}）
        </el-descriptions-item>
        <el-descriptions-item label="周期">
          {{ detail.billingMonths }} 个月 / {{ detail.seatCount }} 席
          （超席 {{ detail.extraSeatCount }}）
        </el-descriptions-item>
        <el-descriptions-item label="小计">¥{{ money(detail.subtotal) }}</el-descriptions-item>
        <el-descriptions-item label="优惠">
          -¥{{ money(detail.discount + detail.couponAmount) }}
          <span v-if="detail.couponAmount > 0" class="muted">
            （券抵扣 ¥{{ money(detail.couponAmount) }}）
          </span>
        </el-descriptions-item>
        <el-descriptions-item label="应付">¥{{ money(detail.payableAmount) }}</el-descriptions-item>
        <el-descriptions-item label="已退">
          ¥{{ money(detail.refundedAmount ?? 0) }}
        </el-descriptions-item>
        <el-descriptions-item label="支付方式">{{ channelLabel(detail.channel) }}</el-descriptions-item>
        <el-descriptions-item label="服务期">
          {{ detail.periodStart }} ~ {{ detail.periodEnd }}
        </el-descriptions-item>
        <el-descriptions-item label="支付时间">{{ detail.paidTime || '-' }}</el-descriptions-item>
        <el-descriptions-item label="创建时间">{{ detail.createTime }}</el-descriptions-item>
      </el-descriptions>

      <el-alert
        v-if="detail && detail.status === 'PENDING'"
        type="warning"
        :closable="false"
        class="pay-tip"
        title="订单待支付"
        description="支付由渠道 SDK 调起（前端支付组件尚未接入）。当前可通过渠道对账或客服手工确认完成支付。"
      />
    </el-drawer>

    <RefundApplyDialog v-model="refundVisible" :order="refundOrder" @submitted="onRefundSubmitted" />
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import AppTable from '@/components/AppTable.vue'
import { billingApi } from '@/api/billing'
import { HttpError } from '@/api/http'
import type { OrderVO } from '@/types/billing'
import { channelLabel, money, orderStatus, orderTypeLabel } from '@/utils/billingDict'
import RefundApplyDialog from './RefundApplyDialog.vue'

/**
 * 我的订单：列表 + 详情 + 退款入口。
 * 只有"已支付/已生效"的订单能申请退款——这个判断与后端一致，
 * 前端先挡一层是为了少一次无效请求，真正的拦截在后端。
 */
const loading = ref(false)
const rows = ref<OrderVO[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const query = reactive<{ status?: string }>({})

const detailVisible = ref(false)
const detail = ref<OrderVO | null>(null)

const refundVisible = ref(false)
const refundOrder = ref<OrderVO | null>(null)

async function load() {
  loading.value = true
  try {
    const result = await billingApi.orders({
      status: query.status,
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

function reload() {
  page.value = 1
  load()
}

async function openDetail(row: OrderVO) {
  detailVisible.value = true
  detail.value = row
  try {
    // 列表里没有 refundedAmount，详情单独拉一次
    detail.value = await billingApi.orderDetail(row.orderNo)
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  }
}

function canRefund(row: OrderVO): boolean {
  if (row.status !== 'PAID' && row.status !== 'EFFECTIVE') return false
  // 已退完的不能再申请
  return (row.refundedAmount ?? 0) < row.payableAmount
}

function openRefund(row: OrderVO) {
  refundOrder.value = row
  refundVisible.value = true
}

function onRefundSubmitted() {
  refundVisible.value = false
  ElMessage.success('退款申请已提交，请在"退款"页查看进度')
  load()
}

onMounted(load)

defineExpose({ reload, load })
</script>

<style scoped>
.toolbar {
  display: flex;
  gap: 10px;
  margin-bottom: 12px;
}
.mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
}
.muted {
  color: var(--tc-text-muted);
  font-size: 12px;
}
.pay-tip {
  margin-top: 16px;
}
</style>
