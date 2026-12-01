<template>
  <div class="invoice-page">
    <div class="page-head">
      <div>
        <div class="eyebrow">INVOICE MANAGEMENT</div>
        <h1>发票管理</h1>
        <p>只能对已支付订单开票；一张订单同时只能有一张有效票，退款前会自动红冲。</p>
      </div>
      <el-button type="primary" @click="openIssue">开具发票</el-button>
    </div>

    <el-card shadow="never">
      <div class="toolbar">
        <el-input v-model="query.tenantId" placeholder="租户 ID" clearable style="width: 130px" @change="reload" />
        <el-input v-model="query.orderNo" placeholder="订单号" clearable style="width: 200px" @change="reload" />
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 130px" @change="reload">
          <el-option label="待开具" value="PENDING" />
          <el-option label="已开具" value="ISSUED" />
          <el-option label="已红冲" value="RED" />
          <el-option label="已作废" value="VOID" />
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
        <el-table-column label="发票号" min-width="170">
          <template #default="{ row }"><span class="mono">{{ row.invoiceNo || '待开具' }}</span></template>
        </el-table-column>
        <el-table-column label="订单号" min-width="180">
          <template #default="{ row }"><span class="mono">{{ row.orderNo }}</span></template>
        </el-table-column>
        <el-table-column label="租户" width="80">
          <template #default="{ row }">{{ row.tenantId }}</template>
        </el-table-column>
        <el-table-column prop="title" label="抬头" min-width="170" show-overflow-tooltip />
        <el-table-column label="金额" width="110" align="right">
          <template #default="{ row }">
            <span :class="{ negative: row.amount < 0 }">¥{{ money(row.amount) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="税额" width="100" align="right">
          <template #default="{ row }">¥{{ money(row.taxAmount) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="invoiceStatus(row.status).type">
              {{ invoiceStatus(row.status).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="开具时间" min-width="150">
          <template #default="{ row }">{{ row.issuedTime ? row.issuedTime.replace('T', ' ').slice(0, 16) : '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 'ISSUED' || row.status === 'PENDING'"
              link
              type="danger"
              @click="openVoid(row)"
            >
              作废红冲
            </el-button>
          </template>
        </el-table-column>
      </AppTable>
    </el-card>

    <el-dialog v-model="issueVisible" title="开具发票" width="520px">
      <el-alert
        type="info"
        :closable="false"
        class="tip"
        title="金额取订单实付"
        description="发票金额由服务端按订单实付计算，不接受手工填写；税额按税率自动拆分。"
      />
      <el-form :model="issueForm" label-width="90px">
        <el-form-item label="订单号" required>
          <el-input v-model="issueForm.orderNo" placeholder="已支付订单号" />
        </el-form-item>
        <el-form-item label="抬头" required><el-input v-model="issueForm.title" /></el-form-item>
        <el-form-item label="税号"><el-input v-model="issueForm.taxNo" /></el-form-item>
        <el-form-item label="税率(%)">
          <el-input-number v-model="issueForm.taxRate" :min="0" :max="13" :precision="2" />
        </el-form-item>
        <el-form-item label="发票号">
          <el-input v-model="issueForm.invoiceNo" placeholder="留空则记为待开具" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="issueVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="issue">开具</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="voidVisible" title="作废并红冲" width="460px">
      <el-alert
        type="warning"
        :closable="false"
        class="tip"
        title="红冲会生成一张负数发票"
        description="负数票指向原票，对账时正负相加为零；原票置为已作废，不再占用‘一单一票’的名额。"
      />
      <el-form label-width="80px">
        <el-form-item label="发票">
          <span class="mono">{{ voidTarget?.invoiceNo || voidTarget?.id }}</span>
        </el-form-item>
        <el-form-item label="原因" required>
          <el-input v-model="voidReason" type="textarea" :rows="3" maxlength="200" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="voidVisible = false">取消</el-button>
        <el-button type="danger" :loading="submitting" @click="doVoid">确认红冲</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import AppTable from '@/components/AppTable.vue'
import { platformApi } from '@/api/platform'
import { HttpError } from '@/api/http'
import type { InvoiceVO } from '@/types/billing'
import { invoiceStatus, money } from '@/utils/billingDict'

/**
 * 平台发票管理：开票与红冲。
 * 注意：作废不是删除。红冲会留一张负数票，这是财务口径，不是实现细节。
 */
const loading = ref(false)
const rows = ref<Array<InvoiceVO & { tenantId?: string }>>([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const query = reactive<{ tenantId?: string; orderNo?: string; status?: string }>({})

const issueVisible = ref(false)
const voidVisible = ref(false)
const submitting = ref(false)
const voidTarget = ref<InvoiceVO | null>(null)
const voidReason = ref('')

const issueForm = reactive({
  orderNo: '',
  title: '',
  taxNo: '',
  taxRate: 6,
  invoiceNo: ''
})

async function load() {
  loading.value = true
  try {
    const result = await platformApi.invoices({
      tenantId: query.tenantId || undefined,
      orderNo: query.orderNo || undefined,
      status: query.status || undefined,
      page: page.value,
      size: size.value
    })
    rows.value = result.items as Array<InvoiceVO & { tenantId?: string }>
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

function openIssue() {
  issueForm.orderNo = ''
  issueForm.title = ''
  issueForm.taxNo = ''
  issueForm.taxRate = 6
  issueForm.invoiceNo = ''
  issueVisible.value = true
}

async function issue() {
  if (!issueForm.orderNo.trim() || !issueForm.title.trim()) {
    ElMessage.warning('订单号与抬头不能为空')
    return
  }
  submitting.value = true
  try {
    await platformApi.issueInvoice({
      orderNo: issueForm.orderNo.trim(),
      invoiceType: 'NORMAL',
      title: issueForm.title.trim(),
      taxNo: issueForm.taxNo || undefined,
      taxRate: issueForm.taxRate,
      invoiceNo: issueForm.invoiceNo || undefined
    })
    ElMessage.success('发票已开具')
    issueVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    submitting.value = false
  }
}

function openVoid(row: InvoiceVO) {
  voidTarget.value = row
  voidReason.value = ''
  voidVisible.value = true
}

async function doVoid() {
  if (!voidTarget.value || !voidReason.value.trim()) {
    ElMessage.warning('请填写红冲原因')
    return
  }
  submitting.value = true
  try {
    await platformApi.voidInvoice(voidTarget.value.id, voidReason.value.trim())
    ElMessage.success('已红冲')
    voidVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    submitting.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.invoice-page {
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
.tip {
  margin-bottom: 14px;
}
.mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
}
.negative {
  color: var(--tc-danger);
}
</style>
