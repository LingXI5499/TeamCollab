<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h2>退款管理</h2>
        <p>审核租户提交的套餐退款申请</p>
      </div>
      <el-button :loading="loading" @click="load">刷新</el-button>
    </div>

    <div class="card card-pad">
      <div class="flex-between" style="margin-bottom: 14px">
        <div class="flex-center">
          <el-select v-model="status" placeholder="退款状态" clearable style="width: 160px" @change="load">
            <el-option label="待审核" value="PENDING" />
            <el-option label="已退款" value="REFUNDED" />
            <el-option label="已拒绝" value="REJECTED" />
          </el-select>
        </div>
        <span class="tiny muted">共 {{ rows.length }} 条退款申请</span>
      </div>
      <el-table v-loading="loading" :data="rows" style="width: 100%">
        <el-table-column prop="refundNo" label="退款单号" min-width="190" />
        <el-table-column prop="orderNo" label="关联订单" min-width="190" />
        <el-table-column prop="tenantName" label="租户" min-width="150" />
        <el-table-column label="金额" width="120">
          <template #default="{ row }">¥ {{ Number(row.amount || 0).toLocaleString() }}</template>
        </el-table-column>
        <el-table-column prop="reason" label="退款原因" min-width="180" show-overflow-tooltip />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }"><StatusTag type="refund" :status="row.status" /></template>
        </el-table-column>
        <el-table-column prop="createdAt" label="申请时间" width="170" />
        <el-table-column prop="auditRemark" label="审核意见" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ row.auditRemark || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <template v-if="row.status === 'PENDING'">
              <el-button link type="success" @click="openAudit(row, true)">同意</el-button>
              <el-button link type="danger" @click="openAudit(row, false)">拒绝</el-button>
            </template>
            <span v-else class="tiny muted">已处理</span>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loading && !rows.length" description="暂无退款申请" :image-size="80" />
    </div>

    <el-dialog v-model="dialog" :title="approved ? '同意退款' : '拒绝退款'" width="480px">
      <div class="stack">
        <div class="refund-info">
          <div class="flex-between">
            <span class="tiny muted">退款单号</span>
            <b>{{ current?.refundNo }}</b>
          </div>
          <div class="flex-between">
            <span class="tiny muted">退款金额</span>
            <b>¥ {{ Number(current?.amount || 0).toLocaleString() }}</b>
          </div>
        </div>
        <el-input
          v-model="remark"
          type="textarea"
          :rows="3"
          :placeholder="approved ? '可填写退款说明（选填）' : '请填写拒绝原因'"
        />
        <el-alert
          v-if="approved"
          type="warning"
          :closable="false"
          title="同意后将取消该租户当前订阅，并可能使其变为已过期状态。"
        />
      </div>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button :type="approved ? 'success' : 'danger'" :loading="saving" @click="submit">
          确认{{ approved ? '同意' : '拒绝' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { platformApi } from '@/api'
import StatusTag from '@/components/StatusTag.vue'

const rows = ref<any[]>([])
const loading = ref(false)
const saving = ref(false)
const status = ref('')
const dialog = ref(false)
const approved = ref(true)
const current = ref<any>(null)
const remark = ref('')

const load = async () => {
  loading.value = true
  try {
    rows.value = await platformApi.refunds({ status: status.value || undefined })
  } finally {
    loading.value = false
  }
}

const openAudit = (row: any, ok: boolean) => {
  current.value = row
  approved.value = ok
  remark.value = ''
  dialog.value = true
}

const submit = async () => {
  if (!approved.value && !remark.value.trim()) {
    ElMessage.warning('请填写拒绝原因')
    return
  }
  saving.value = true
  try {
    await platformApi.auditRefund(current.value.id, {
      approved: approved.value,
      remark: remark.value.trim()
    })
    ElMessage.success(approved.value ? '退款已同意' : '退款已拒绝')
    dialog.value = false
    await load()
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.refund-info {
  background: #f8fafc;
  border-radius: 10px;
  padding: 12px;
  display: flex;
  flex-direction: column;
  gap: 8px;
  font-size: 13px;
}
</style>
