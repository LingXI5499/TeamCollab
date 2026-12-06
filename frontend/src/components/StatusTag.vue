<template>
  <el-tag :type="tagType" effect="light" round>{{ label }}</el-tag>
</template>

<script setup lang="ts">
import { computed } from 'vue'

const props = defineProps<{ type: string; status: string }>()

const labels: Record<string, Record<string, string>> = {
  task: {
    NOT_STARTED: '未开始',
    IN_PROGRESS: '进行中',
    OVERDUE: '逾期',
    DONE: '结束',
    ARCHIVED: '归档'
  },
  project: {
    PLANNING: '规划中',
    ACTIVE: '进行中',
    COMPLETED: '已完成',
    ARCHIVED: '已归档'
  },
  tenant: {
    TRIAL: '试用中',
    ACTIVE: '正式',
    EXPIRED: '已过期',
    DISABLED: '已停用'
  },
  order: {
    CREATED: '待支付',
    PAID: '已支付',
    ACTIVE: '已开通',
    REFUNDING: '退款中',
    REFUNDED: '已退款',
    CLOSED: '已关闭'
  },
  refund: {
    PENDING: '待审核',
    APPROVED: '已同意',
    REJECTED: '已拒绝',
    REFUNDED: '已退款'
  },
  subscription: {
    TRIAL: '试用中',
    ACTIVE: '有效',
    EXPIRED: '已过期',
    CANCELLED: '已取消'
  }
}

const tagTypes: Record<string, Record<string, string>> = {
  task: { NOT_STARTED: 'info', IN_PROGRESS: 'primary', OVERDUE: 'danger', DONE: 'success', ARCHIVED: '' },
  project: { PLANNING: 'info', ACTIVE: 'primary', COMPLETED: 'success', ARCHIVED: '' },
  tenant: { TRIAL: 'warning', ACTIVE: 'success', EXPIRED: 'danger', DISABLED: 'info' },
  order: { CREATED: 'info', PAID: 'warning', ACTIVE: 'success', REFUNDING: 'warning', REFUNDED: 'danger', CLOSED: 'info' },
  refund: { PENDING: 'warning', APPROVED: 'primary', REJECTED: 'info', REFUNDED: 'success' },
  subscription: { TRIAL: 'warning', ACTIVE: 'success', EXPIRED: 'danger', CANCELLED: 'info' }
}

const label = computed(() => labels[props.type]?.[props.status] || props.status || '-')
const tagType = computed(() => (tagTypes[props.type]?.[props.status] || 'info') as any)
</script>
