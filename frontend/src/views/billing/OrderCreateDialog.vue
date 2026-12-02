<template>
  <el-dialog v-model="visible" title="确认订单" width="560px" :close-on-click-modal="false">
    <div v-if="plan" class="plan-brief">
      <span class="name">{{ plan.planName }}</span>
      <span class="price">¥{{ money(plan.monthlyPrice) }} / 月</span>
    </div>

    <el-form :model="form" label-width="96px" class="form">
      <el-form-item label="购买时长">
        <el-radio-group v-model="form.billingMonths" @change="recalc">
          <el-radio-button :value="1">1 个月</el-radio-button>
          <el-radio-button :value="12">12 个月</el-radio-button>
          <el-radio-button :value="24">24 个月</el-radio-button>
        </el-radio-group>
      </el-form-item>

      <el-form-item label="席位数">
        <el-input-number v-model="form.seatCount" :min="1" :max="500" @change="recalc" />
        <span class="hint">
          套餐含 {{ plan?.seatLimit ?? 0 }} 席，超出部分 ¥{{ money(plan?.seatPrice) }}/席/月
        </span>
      </el-form-item>

      <el-form-item label="支付方式">
        <el-select v-model="form.channel" style="width: 200px">
          <el-option label="微信支付" value="WECHAT" />
          <el-option label="支付宝" value="ALIPAY" />
          <el-option label="对公转账" value="BANK" />
        </el-select>
      </el-form-item>

      <el-form-item label="优惠券">
        <el-input v-model="form.couponCode" placeholder="选填，下单时校验" clearable style="width: 200px" />
      </el-form-item>
    </el-form>

    <el-alert type="info" :closable="false" class="estimate">
      <template #title>
        <div class="estimate-line">
          <span>小计 ¥{{ money(estimate.subtotal) }}</span>
          <span v-if="estimate.discount > 0">年付优惠 -¥{{ money(estimate.discount) }}</span>
          <span class="payable">预估应付 ¥{{ money(estimate.payable) }}</span>
        </div>
      </template>
      <div class="estimate-tip">最终金额由服务端按套餐快照重算（含优惠券），以下单结果为准。</div>
    </el-alert>

    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="submitting" @click="submit">提交订单</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { billingApi } from '@/api/billing'
import { HttpError } from '@/api/http'
import type { PlanVO } from '@/types/billing'
import { money } from '@/utils/billingDict'

/**
 * 下单弹窗。
 *
 * 两点刻意设计：
 * 1. 页面只做"预估"：后端会按套餐快照重算，前端算得再准也不能作为依据，
 *    所以金额区域明确标注"以下单结果为准"，避免客户拿截图争论。
 * 2. idempotencyKey 在打开弹窗时生成一次：用户连点提交只会成一单，
 *    这是后端幂等的入口（重复提交返回同一张单）。
 */
const props = defineProps<{ modelValue: boolean; plan: PlanVO | null }>()
const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'created'): void
}>()

const visible = computed({
  get: () => props.modelValue,
  set: (v: boolean) => emit('update:modelValue', v)
})

const submitting = ref(false)
const idempotencyKey = ref('')

const form = reactive({
  billingMonths: 12,
  seatCount: 1,
  channel: 'WECHAT',
  couponCode: ''
})

// 打开弹窗时重置：时长默认年付（有折扣），席位默认套餐内含数
watch(
  () => props.modelValue,
  (open) => {
    if (!open) return
    form.billingMonths = 12
    form.seatCount = props.plan?.seatLimit ?? 1
    form.channel = 'WECHAT'
    form.couponCode = ''
    idempotencyKey.value = genKey()
  }
)

// 与后端同一套算法：小计 = 月价×月数 + 超席单价×超席数×月数；≥12 个月按 yearDiscount 打折
const estimate = computed(() => {
  const plan = props.plan
  if (!plan) return { subtotal: 0, discount: 0, payable: 0 }
  const extraSeat = Math.max(0, form.seatCount - plan.seatLimit)
  const subtotal = plan.monthlyPrice * form.billingMonths
    + plan.seatPrice * extraSeat * form.billingMonths
  const discount = form.billingMonths >= 12 && plan.yearDiscount < 1
    ? subtotal * (1 - plan.yearDiscount)
    : 0
  return {
    subtotal: round(subtotal),
    discount: round(discount),
    payable: round(Math.max(0, subtotal - discount))
  }
})

function recalc() {
  // computed 会自动重算，这里保留函数是为了给 el-input-number 的 change 事件一个落点
}

async function submit() {
  if (!props.plan) return
  submitting.value = true
  try {
    const order = await billingApi.createOrder({
      planCode: props.plan.planCode,
      orderType: 'NEW',
      billingMonths: form.billingMonths,
      seatCount: form.seatCount,
      channel: form.channel,
      couponCode: form.couponCode || undefined,
      idempotencyKey: idempotencyKey.value
    })
    if (order.payableAmount === 0) {
      ElMessage.success('订单已免费开通，权益已生效')
    } else {
      ElMessage.success(`订单 ${order.orderNo} 已创建，应付 ¥${money(order.payableAmount)}`)
    }
    emit('created')
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    submitting.value = false
  }
}

function round(value: number): number {
  return Math.round(value * 100) / 100
}

// 幂等键：优先用 crypto.randomUUID，老浏览器退回时间戳+随机数
function genKey(): string {
  if (typeof crypto !== 'undefined' && 'randomUUID' in crypto) {
    return crypto.randomUUID()
  }
  return `ord-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`
}
</script>

<style scoped>
.plan-brief {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  padding: 10px 14px;
  background: var(--tc-primary-soft);
  border-radius: 8px;
  margin-bottom: 16px;
}
.plan-brief .name {
  font-weight: 600;
  color: var(--tc-text);
}
.plan-brief .price {
  color: var(--tc-primary);
  font-weight: 600;
}
.hint {
  margin-left: 10px;
  font-size: 12px;
  color: var(--tc-text-muted);
}
.estimate-line {
  display: flex;
  gap: 18px;
  align-items: center;
  font-size: 13px;
}
.estimate-line .payable {
  margin-left: auto;
  font-weight: 700;
  color: var(--tc-primary);
}
.estimate-tip {
  margin-top: 4px;
  font-size: 12px;
  color: var(--tc-text-muted);
}
</style>
