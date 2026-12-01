<template>
  <div class="recon-page">
    <div class="page-head">
      <div>
        <div class="eyebrow">RECONCILIATION</div>
        <h1>对账</h1>
        <p>导入渠道账单逐笔比对，差异进入差异池；处理差异必须写说明，谁处理的会留痕。</p>
      </div>
      <div class="page-actions">
        <el-badge :value="openCount" :hidden="!openCount">
          <el-tag type="warning">未处理差异</el-tag>
        </el-badge>
        <el-button @click="load">刷新</el-button>
      </div>
    </div>

    <el-card shadow="never" class="import-card">
      <div class="import-head">
        <b>导入渠道账单</b>
        <span class="muted">粘贴渠道导出的 JSON 数组，重复导入同一笔不会重复记账</span>
      </div>
      <el-form inline>
        <el-form-item label="渠道">
          <el-select v-model="importForm.channel" style="width: 140px">
            <el-option label="微信支付" value="WECHAT" />
            <el-option label="支付宝" value="ALIPAY" />
            <el-option label="对公转账" value="BANK" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="importing" @click="doImport">导入并比对</el-button>
        </el-form-item>
      </el-form>
      <el-input
        v-model="importForm.raw"
        type="textarea"
        :rows="4"
        placeholder='[{"tradeNo":"WX-001","billType":"PAY","amount":2294.40,"billTime":"2026-12-01 10:00:00"}]'
      />
    </el-card>

    <el-card shadow="never">
      <div class="toolbar">
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 140px" @change="reload">
          <el-option label="待处理" value="OPEN" />
          <el-option label="已处理" value="RESOLVED" />
          <el-option label="已忽略" value="IGNORED" />
        </el-select>
        <el-select v-model="query.channel" placeholder="全部渠道" clearable style="width: 140px" @change="reload">
          <el-option label="微信支付" value="WECHAT" />
          <el-option label="支付宝" value="ALIPAY" />
          <el-option label="对公转账" value="BANK" />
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
        <el-table-column label="差异号" min-width="170">
          <template #default="{ row }"><span class="mono">{{ row.diffNo }}</span></template>
        </el-table-column>
        <el-table-column label="类型" width="150">
          <template #default="{ row }">
            <el-tag size="small" type="danger">{{ DIFF_TYPE[row.diffType] || row.diffType }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="渠道流水" min-width="170">
          <template #default="{ row }"><span class="mono">{{ row.tradeNo }}</span></template>
        </el-table-column>
        <el-table-column label="订单号" min-width="180">
          <template #default="{ row }">
            <span v-if="row.orderNo" class="mono">{{ row.orderNo }}</span>
            <span v-else class="muted">未匹配</span>
          </template>
        </el-table-column>
        <el-table-column label="金额" width="110" align="right">
          <template #default="{ row }">¥{{ money(row.amount) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 'OPEN' ? 'warning' : 'info'">
              {{ row.status === 'OPEN' ? '待处理' : row.status === 'RESOLVED' ? '已处理' : '已忽略' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="handleRemark" label="处理说明" min-width="180" show-overflow-tooltip />
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 'OPEN'" link type="primary" @click="openResolve(row)">处理</el-button>
          </template>
        </el-table-column>
      </AppTable>
    </el-card>

    <el-dialog v-model="resolveVisible" title="处理差异" width="480px">
      <el-form label-width="90px">
        <el-form-item label="差异号"><span class="mono">{{ target?.diffNo }}</span></el-form-item>
        <el-form-item label="类型">{{ DIFF_TYPE[target?.diffType || ''] || target?.diffType }}</el-form-item>
        <el-form-item label="处理结论">
          <el-radio-group v-model="resolveForm.status">
            <el-radio value="RESOLVED">已查清</el-radio>
            <el-radio value="IGNORED">忽略（不影响结算）</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="说明" required>
          <el-input v-model="resolveForm.remark" type="textarea" :rows="3" maxlength="200" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="resolveVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="doResolve">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import AppTable from '@/components/AppTable.vue'
import { DIFF_TYPE, platformApi, type ReconDiffVO } from '@/api/platform'
import { HttpError } from '@/api/http'
import { money } from '@/utils/billingDict'

/**
 * 对账工作台。
 * 导入用 JSON 文本而不是文件上传：渠道后台大多能直接复制，且避免为一次性动作加解析依赖。
 * 后续接渠道 API 后，把 doImport 换成拉取即可，差异池与处理逻辑不用动。
 */
const loading = ref(false)
const importing = ref(false)
const submitting = ref(false)
const rows = ref<ReconDiffVO[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const openCount = ref(0)
const query = reactive<{ status?: string; channel?: string }>({})

const resolveVisible = ref(false)
const target = ref<ReconDiffVO | null>(null)
const resolveForm = reactive<{ status: 'RESOLVED' | 'IGNORED'; remark: string }>({
  status: 'RESOLVED',
  remark: ''
})

const importForm = reactive({ channel: 'WECHAT', raw: '' })

async function load() {
  loading.value = true
  try {
    const [result, count] = await Promise.all([
      platformApi.reconDiffs({
        status: query.status || undefined,
        channel: query.channel || undefined,
        page: page.value,
        size: size.value
      }),
      platformApi.openDiffCount()
    ])
    rows.value = result.items
    total.value = result.total
    openCount.value = count.open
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

async function doImport() {
  if (!importForm.raw.trim()) {
    ElMessage.warning('请粘贴渠道账单 JSON')
    return
  }
  let bills: unknown
  try {
    bills = JSON.parse(importForm.raw)
  } catch {
    ElMessage.error('不是合法的 JSON')
    return
  }
  if (!Array.isArray(bills) || bills.length === 0) {
    ElMessage.warning('账单必须是非空数组')
    return
  }
  importing.value = true
  try {
    const result = await platformApi.importBills({
      channel: importForm.channel,
      bills: bills as never
    })
    ElMessage.success(`导入 ${result.imported} 笔，新增差异 ${result.newDiffs} 条`)
    importForm.raw = ''
    await load()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    importing.value = false
  }
}

function openResolve(row: ReconDiffVO) {
  target.value = row
  resolveForm.status = 'RESOLVED'
  resolveForm.remark = ''
  resolveVisible.value = true
}

async function doResolve() {
  if (!target.value || !resolveForm.remark.trim()) {
    ElMessage.warning('请填写处理说明')
    return
  }
  submitting.value = true
  try {
    await platformApi.resolveDiff(target.value.id, resolveForm.status, resolveForm.remark.trim())
    ElMessage.success('已处理')
    resolveVisible.value = false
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
.recon-page {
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
.page-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}
.import-head {
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin-bottom: 10px;
}
.import-head b {
  font-size: 14px;
  color: var(--tc-text);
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
.muted {
  color: var(--tc-text-muted);
  font-size: 12px;
}
</style>
