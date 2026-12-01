<template>
  <div class="refund-section">
    <div class="toolbar">
      <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 150px" @change="reload">
        <el-option label="待初审" value="APPLIED" />
        <el-option label="待终审" value="REVIEWING" />
        <el-option label="已退款" value="REFUNDED" />
        <el-option label="已驳回" value="REJECTED" />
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
      <el-table-column prop="refundNo" label="退款单号" min-width="180">
        <template #default="{ row }"><span class="mono">{{ row.refundNo }}</span></template>
      </el-table-column>
      <el-table-column prop="orderNo" label="原订单" min-width="180">
        <template #default="{ row }"><span class="mono">{{ row.orderNo }}</span></template>
      </el-table-column>
      <el-table-column label="应退金额" width="120" align="right">
        <template #default="{ row }">
          <span class="amount">¥{{ money(row.refundAmount) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag size="small" :type="refundStatus(row.status).type">
            {{ refundStatus(row.status).label }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="退款方式" width="100">
        <template #default="{ row }">{{ row.way === 'ORIGINAL' ? '原路退回' : '对公转账' }}</template>
      </el-table-column>
      <el-table-column prop="appliedTime" label="申请时间" min-width="160" />
      <el-table-column label="操作" width="90" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">进度</el-button>
        </template>
      </el-table-column>
    </AppTable>

    <el-drawer v-model="detailVisible" title="退款进度" size="440px">
      <template v-if="detail">
        <el-steps :active="stepIndex" :process-status="failed ? 'error' : 'process'" align-center>
          <el-step title="已申请" />
          <el-step title="客服初审" />
          <el-step title="超管终审" />
          <el-step title="退款完成" />
        </el-steps>

        <el-alert
          v-if="failed"
          type="error"
          :closable="false"
          class="fail-tip"
          :title="detail.status === 'REJECTED' ? '申请被驳回' : '退款失败'"
          :description="detail.rejectReason || '请联系客服处理'"
        />

        <el-descriptions :column="1" border class="detail">
          <el-descriptions-item label="退款单号">{{ detail.refundNo }}</el-descriptions-item>
          <el-descriptions-item label="原订单">{{ detail.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="应退金额">¥{{ money(detail.refundAmount) }}</el-descriptions-item>
          <el-descriptions-item label="已用扣减">¥{{ money(detail.usedAmount) }}</el-descriptions-item>
          <el-descriptions-item label="折扣扣回">¥{{ money(detail.discountBack) }}</el-descriptions-item>
          <el-descriptions-item label="券抵扣（不退）">¥{{ money(detail.couponAmount) }}</el-descriptions-item>
          <el-descriptions-item label="退款原因">{{ detail.reason }}</el-descriptions-item>
          <el-descriptions-item label="申请时间">{{ detail.appliedTime }}</el-descriptions-item>
          <el-descriptions-item label="初审时间">{{ detail.reviewedTime || '-' }}</el-descriptions-item>
          <el-descriptions-item label="终审时间">{{ detail.approvedTime || '-' }}</el-descriptions-item>
          <el-descriptions-item label="到账时间">{{ detail.refundedTime || '-' }}</el-descriptions-item>
        </el-descriptions>
      </template>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import AppTable from '@/components/AppTable.vue'
import { billingApi } from '@/api/billing'
import { HttpError } from '@/api/http'
import type { RefundVO } from '@/types/billing'
import { money, refundStatus, refundStepIndex } from '@/utils/billingDict'

/**
 * 我的退款：列表 + 进度抽屉。
 * 进度用 el-steps 表达"申请→初审→终审→到账"四段，
 * 驳回/失败时把 active 置为 0 并标红，避免出现"进度条卡在中间"的误导。
 */
const loading = ref(false)
const rows = ref<RefundVO[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const query = reactive<{ status?: string }>({})

const detailVisible = ref(false)
const detail = ref<RefundVO | null>(null)

const failed = computed(() => detail.value?.status === 'REJECTED' || detail.value?.status === 'FAILED')
const stepIndex = computed(() => (failed.value ? 0 : refundStepIndex(detail.value?.status)))

async function load() {
  loading.value = true
  try {
    const result = await billingApi.refunds({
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

async function openDetail(row: RefundVO) {
  detailVisible.value = true
  detail.value = row
  try {
    detail.value = await billingApi.refundDetail(row.refundNo)
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  }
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
.amount {
  font-weight: 600;
  color: var(--tc-text);
}
.detail {
  margin-top: 18px;
}
.fail-tip {
  margin-top: 14px;
}
</style>
