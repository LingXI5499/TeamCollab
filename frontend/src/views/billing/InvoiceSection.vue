<template>
  <div class="invoice-section">
    <el-alert
      type="info"
      :closable="false"
      class="tip"
      title="开票说明"
      description="发票由平台客服在收到款项后开具；已开票订单若发生退款，会先红冲再退款。如有特殊抬头需求请联系客服。"
    />

    <AppTable
      :data="rows"
      :total="total"
      v-model:page="page"
      v-model:size="size"
      :loading="loading"
      @update:page="load"
      @update:size="load"
    >
      <el-table-column prop="invoiceNo" label="发票号" min-width="170">
        <template #default="{ row }">
          <span class="mono">{{ row.invoiceNo || '待开具' }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="orderNo" label="订单号" min-width="180">
        <template #default="{ row }"><span class="mono">{{ row.orderNo }}</span></template>
      </el-table-column>
      <el-table-column prop="title" label="抬头" min-width="180" show-overflow-tooltip />
      <el-table-column label="金额" width="120" align="right">
        <template #default="{ row }">
          <span :class="{ negative: row.amount < 0 }">¥{{ money(row.amount) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="税额" width="110" align="right">
        <template #default="{ row }">¥{{ money(row.taxAmount) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag size="small" :type="invoiceStatus(row.status).type">
            {{ invoiceStatus(row.status).label }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="开具时间" min-width="160">
        <template #default="{ row }">{{ row.issuedTime || '-' }}</template>
      </el-table-column>
    </AppTable>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import AppTable from '@/components/AppTable.vue'
import { billingApi } from '@/api/billing'
import { HttpError } from '@/api/http'
import type { InvoiceVO } from '@/types/billing'
import { invoiceStatus, money } from '@/utils/billingDict'

/**
 * 我的发票：只读。开票动作在平台侧（客服/财务），
 * 租户能看到"待开具/已开具/已红冲"，红冲票金额为负，前端标红。
 */
const loading = ref(false)
const rows = ref<InvoiceVO[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(20)

async function load() {
  loading.value = true
  try {
    const result = await billingApi.invoices({ page: page.value, size: size.value })
    rows.value = result.items
    total.value = result.total
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.tip {
  margin-bottom: 12px;
}
.mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
}
.negative {
  color: var(--tc-danger);
}
</style>
