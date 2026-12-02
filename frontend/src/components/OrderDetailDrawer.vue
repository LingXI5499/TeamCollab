<template>
  <el-drawer
    :model-value="modelValue"
    title="订单详情"
    size="480px"
    @update:model-value="(v: boolean) => emit('update:modelValue', v)"
  >
    <template v-if="order">
      <div class="detail-head">
        <div>
          <strong class="order-no">{{ order.orderNo }}</strong>
          <p class="created">创建于 {{ timeText(order.createTime) }}</p>
        </div>
        <el-tag :type="orderStatus(order.status).type">{{ orderStatus(order.status).label }}</el-tag>
      </div>

      <div class="amount-band">
        <div>
          <span class="label">应付金额</span>
          <strong class="amount">¥{{ money(order.payableAmount) }}</strong>
        </div>
        <span v-if="order.paidTime" class="paid-at">支付于 {{ timeText(order.paidTime) }}</span>
        <span v-else class="paid-at">尚未支付</span>
      </div>

      <el-descriptions :column="1" border>
        <el-descriptions-item v-if="tenantName" label="租户">{{ tenantName }}</el-descriptions-item>
        <el-descriptions-item label="订单类型">{{ orderTypeLabel(order.orderType) }}</el-descriptions-item>
        <el-descriptions-item label="套餐 / 周期">
          {{ order.planCode }}（v{{ order.planVersion }}）· {{ order.billingMonths }} 个月
        </el-descriptions-item>
        <el-descriptions-item label="席位">
          {{ order.seatCount }} 席<template v-if="order.extraSeatCount > 0">（超席 {{ order.extraSeatCount }}）</template>
        </el-descriptions-item>
        <el-descriptions-item label="金额口径">
          小计 ¥{{ money(order.subtotal) }} − 优惠 ¥{{ money(order.discount) }} − 券 ¥{{ money(order.couponAmount) }}
        </el-descriptions-item>
        <el-descriptions-item label="已退金额">¥{{ money(order.refundedAmount ?? 0) }}</el-descriptions-item>
        <el-descriptions-item label="支付方式">{{ channelLabel(order.channel) }}</el-descriptions-item>
        <el-descriptions-item label="服务期">{{ periodText }}</el-descriptions-item>
      </el-descriptions>

      <el-alert
        v-if="isPending"
        class="pending-tip"
        type="warning"
        :closable="false"
        title="订单尚未支付"
        :description="pendingDescription"
      />

      <div v-if="canClose && isPending" class="drawer-actions">
        <el-button type="danger" plain :loading="closing" @click="emit('close-order', order)">
          关闭订单
        </el-button>
      </div>
    </template>
  </el-drawer>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import type { OrderVO } from '@/types/billing'
import { channelLabel, money, orderStatus, orderTypeLabel } from '@/utils/billingDict'

/**
 * 订单详情抽屉：平台侧与团队侧共用。
 * 平台多一个“关闭待支付订单”的动作，团队侧只读，避免两套详情各写一份。
 */
const props = withDefaults(
  defineProps<{
    modelValue: boolean
    order: OrderVO | null
    tenantName?: string
    canClose?: boolean
    closing?: boolean
  }>(),
  { tenantName: '', canClose: false, closing: false }
)

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'close-order', order: OrderVO): void
}>()

const isPending = computed(() => ['CREATED', 'PENDING'].includes(props.order?.status || ''))

// 平台侧有关单能力，团队侧只能等平台确认，两边的提示语不能共用一句
const pendingDescription = computed(() =>
  props.canClose
    ? '支付由渠道回调确认；关闭订单后不可恢复，已锁定的优惠券会释放。'
    : '支付由平台确认到账，到账后订单自动生效；如需取消请联系平台客服。'
)

// 待支付订单还没有服务期，不要把两个“待支付”拼成区间
const periodText = computed(() => {
  const order = props.order
  if (!order) return '-'
  if (order.periodStart && order.periodEnd) return `${order.periodStart} 至 ${order.periodEnd}`
  if (isPending.value) return '支付后生效'
  return '-'
})

function timeText(value?: string): string {
  return value ? value.replace('T', ' ').slice(0, 16) : '-'
}
</script>

<style scoped>
.detail-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
}
.order-no {
  color: var(--tc-text);
  font-family: var(--tc-font-figure);
  font-size: 14px;
  font-weight: 600;
}
.created {
  margin: 5px 0 0;
  color: var(--tc-text-muted);
  font-size: 11.5px;
}
.amount-band {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 18px;
  padding: 16px;
  border-radius: var(--tc-radius);
  background: var(--tc-primary-soft);
}
.label {
  display: block;
  margin-bottom: 6px;
  color: var(--tc-text-secondary);
  font-size: 11.5px;
}
.amount {
  color: var(--tc-text);
  font-family: var(--tc-font-figure);
  font-size: 24px;
  font-weight: 600;
  letter-spacing: -0.02em;
}
.paid-at {
  color: var(--tc-text-secondary);
  font-size: 11.5px;
}
.pending-tip {
  margin-top: 18px;
}
.drawer-actions {
  display: flex;
  justify-content: flex-end;
  margin-top: 18px;
  padding-top: 16px;
  border-top: 1px solid var(--tc-border);
}
</style>
