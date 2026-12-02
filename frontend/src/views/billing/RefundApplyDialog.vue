<template>
  <el-dialog v-model="visible" title="申请退款" width="520px" :close-on-click-modal="false">
    <el-alert
      type="info"
      :closable="false"
      class="tip"
      title="退款按未使用天数折算"
      description="应退金额 = 实付 × 剩余天数 / 服务期总天数，优惠券抵扣部分不退回。最终金额由客服初审、超管终审确定。"
    />

    <el-form :model="form" label-width="96px" class="form">
      <el-form-item label="订单号">
        <span class="mono">{{ order?.orderNo }}</span>
      </el-form-item>
      <el-form-item label="实付金额">
        ¥{{ money(order?.payableAmount) }}
      </el-form-item>
      <el-form-item label="当前可退">
        <span class="refundable">¥{{ money(refundable) }}</span>
        <span class="hint">（已退与在途之后剩余）</span>
      </el-form-item>

      <el-form-item label="退款方式">
        <el-radio-group v-model="form.way">
          <el-radio value="ORIGINAL">原路退回</el-radio>
          <el-radio value="BANK">对公转账</el-radio>
        </el-radio-group>
      </el-form-item>

      <el-form-item label="退款原因" required>
        <el-select v-model="form.reasonCode" style="width: 100%" @change="fillReason">
          <el-option label="团队缩减，不再需要" value="SERVICE" />
          <el-option label="功能不符合预期" value="FEATURE" />
          <el-option label="重复购买" value="DUPLICATE" />
          <el-option label="其它" value="OTHER" />
        </el-select>
      </el-form-item>

      <el-form-item label="补充说明">
        <el-input v-model="form.reason" type="textarea" :rows="3" maxlength="200" show-word-limit />
      </el-form-item>

      <el-form-item label="凭证">
        <el-input v-model="form.note" placeholder="选填：截图链接或说明，便于客服核实" />
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="submitting" @click="submit">提交申请</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { billingApi } from '@/api/billing'
import { HttpError } from '@/api/http'
import type { OrderVO } from '@/types/billing'
import { money } from '@/utils/billingDict'

/**
 * 退款申请弹窗。
 * 先查"可退上限"再让用户填——不查的话用户提交后才发现超额，体验很差。
 */
const props = defineProps<{ modelValue: boolean; order: OrderVO | null }>()
const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'submitted'): void
}>()

const visible = computed({
  get: () => props.modelValue,
  set: (v: boolean) => emit('update:modelValue', v)
})

const submitting = ref(false)
const refundable = ref(0)

const form = reactive({
  way: 'ORIGINAL' as 'ORIGINAL' | 'BANK',
  reasonCode: 'SERVICE',
  reason: '团队缩减，不再需要该套餐',
  note: ''
})

watch(
  () => props.modelValue,
  async (open) => {
    if (!open || !props.order) return
    form.way = 'ORIGINAL'
    form.reasonCode = 'SERVICE'
    form.reason = '团队缩减，不再需要该套餐'
    form.note = ''
    try {
      refundable.value = await billingApi.refundable(props.order.orderNo)
    } catch (e) {
      refundable.value = 0
      ElMessage.error((e as HttpError).message)
    }
  }
)

function fillReason(code: string) {
  const map: Record<string, string> = {
    SERVICE: '团队缩减，不再需要该套餐',
    FEATURE: '功能不符合预期',
    DUPLICATE: '重复购买',
    OTHER: ''
  }
  form.reason = map[code] ?? ''
}

async function submit() {
  if (!props.order) return
  if (!form.reason.trim()) {
    ElMessage.warning('请填写退款原因')
    return
  }
  submitting.value = true
  try {
    await billingApi.applyRefund({
      orderNo: props.order.orderNo,
      way: form.way,
      reasonCode: form.reasonCode,
      reason: form.reason,
      note: form.note || undefined
    })
    emit('submitted')
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.tip {
  margin-bottom: 16px;
}
.mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
}
.refundable {
  font-size: 18px;
  font-weight: 700;
  color: var(--tc-primary);
}
.hint {
  margin-left: 8px;
  font-size: 12px;
  color: var(--tc-text-muted);
}
</style>
