<template>
  <div class="dunning-page">
    <div class="page-head">
      <div>
        <div class="eyebrow">DUNNING BOARD</div>
        <h1>催收看板</h1>
        <p>支付成功即生成整条催收链（到期前 7/3/1 天、逾期 1/7 天、逾期 8 天停服）；付款后整链自动结束。</p>
      </div>
      <el-button @click="load">刷新</el-button>
    </div>

    <el-card shadow="never">
      <div class="toolbar">
        <el-input v-model="query.tenantId" placeholder="租户 ID" clearable style="width: 130px" @change="reload" />
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 140px" @change="reload">
          <el-option label="待执行" value="PENDING" />
          <el-option label="已发送" value="SENT" />
          <el-option label="已跳过" value="SKIPPED" />
          <el-option label="已结束" value="DONE" />
        </el-select>
        <el-select v-model="query.stage" placeholder="全部阶段" clearable style="width: 180px" @change="reload">
          <el-option v-for="(label, code) in DUNNING_STAGE" :key="code" :label="label" :value="code" />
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
        <el-table-column label="订单号" min-width="180">
          <template #default="{ row }"><span class="mono">{{ row.orderNo }}</span></template>
        </el-table-column>
        <el-table-column label="租户" width="80">
          <template #default="{ row }">{{ row.tenantId }}</template>
        </el-table-column>
        <el-table-column label="阶段" width="160">
          <template #default="{ row }">
            <el-tag size="small" :type="row.stage === 'SUSPEND' ? 'danger' : 'info'">
              {{ DUNNING_STAGE[row.stage] || row.stage }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="taskStatus(row.status).type">{{ taskStatus(row.status).label }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="已催次数" width="100" align="right">
          <template #default="{ row }">{{ row.remindCount }}</template>
        </el-table-column>
        <el-table-column label="计划执行" min-width="160">
          <template #default="{ row }">{{ row.nextRunAt ? row.nextRunAt.replace('T', ' ').slice(0, 16) : '-' }}</template>
        </el-table-column>
        <el-table-column label="上次发送" min-width="160">
          <template #default="{ row }">{{ row.lastSentAt ? row.lastSentAt.replace('T', ' ').slice(0, 16) : '-' }}</template>
        </el-table-column>
        <el-table-column prop="note" label="备注" min-width="150" show-overflow-tooltip />
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.status !== 'DONE'"
              link
              type="primary"
              @click="remind(row)"
            >
              立即催
            </el-button>
            <el-button
              v-if="row.status === 'PENDING'"
              link
              type="warning"
              @click="openSkip(row)"
            >
              跳过
            </el-button>
            <el-button
              v-if="row.status === 'SKIPPED'"
              link
              type="primary"
              @click="restore(row)"
            >
              恢复
            </el-button>
          </template>
        </el-table-column>
      </AppTable>
    </el-card>

    <el-dialog v-model="skipVisible" title="跳过本次催收" width="440px">
      <el-alert
        type="info"
        :closable="false"
        class="tip"
        title="跳过不是暂停整条链"
        description="只跳过这一次提醒，后续阶段仍会按计划执行；要彻底停掉请让客户完成支付或退款。"
      />
      <el-form label-width="80px">
        <el-form-item label="原因" required>
          <el-input v-model="skipNote" type="textarea" :rows="3" maxlength="200" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="skipVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="doSkip">确认跳过</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import AppTable from '@/components/AppTable.vue'
import { DUNNING_STAGE, platformApi, type DunningTaskVO } from '@/api/platform'
import { HttpError } from '@/api/http'

/**
 * 催收看板。
 * 三个动作的语义要分清（写错会导致客户被重复骚扰）：
 *   立即催 → 抢占后立刻发一条，不影响后续阶段
 *   跳过   → 这一阶段不发，后续阶段照常
 *   恢复   → 把跳过的任务重新排到 1 小时后，不立即发
 */
const loading = ref(false)
const submitting = ref(false)
const rows = ref<DunningTaskVO[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const query = reactive<{ tenantId?: string; status?: string; stage?: string }>({})

const skipVisible = ref(false)
const skipNote = ref('')
const skipTarget = ref<DunningTaskVO | null>(null)

function taskStatus(status: string): { label: string; type: 'success' | 'warning' | 'danger' | 'info' } {
  switch (status) {
    case 'PENDING':
      return { label: '待执行', type: 'warning' }
    case 'RUNNING':
      return { label: '执行中', type: 'warning' }
    case 'SENT':
      return { label: '已发送', type: 'success' }
    case 'SKIPPED':
      return { label: '已跳过', type: 'info' }
    case 'DONE':
      return { label: '已结束', type: 'info' }
    default:
      return { label: status, type: 'info' }
  }
}

async function load() {
  loading.value = true
  try {
    const result = await platformApi.dunningTasks({
      tenantId: query.tenantId || undefined,
      status: query.status || undefined,
      stage: query.stage || undefined,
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
  void load()
}

async function remind(row: DunningTaskVO) {
  try {
    await ElMessageBox.confirm(
      `立即向租户 ${row.tenantId} 发送「${DUNNING_STAGE[row.stage] || row.stage}」提醒？`,
      '手工催收',
      { type: 'warning' }
    )
    await platformApi.remindDunning(row.id)
    ElMessage.success('已发送')
    await load()
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') {
      ElMessage.error((e as HttpError).message)
    }
  }
}

function openSkip(row: DunningTaskVO) {
  skipTarget.value = row
  skipNote.value = ''
  skipVisible.value = true
}

async function doSkip() {
  if (!skipTarget.value || !skipNote.value.trim()) {
    ElMessage.warning('请填写跳过原因')
    return
  }
  submitting.value = true
  try {
    await platformApi.patchDunning(skipTarget.value.id, 'SKIPPED', skipNote.value.trim())
    ElMessage.success('已跳过')
    skipVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    submitting.value = false
  }
}

async function restore(row: DunningTaskVO) {
  try {
    await platformApi.patchDunning(row.id, 'PENDING', '恢复催收')
    ElMessage.success('已恢复，1 小时后执行')
    await load()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  }
}

onMounted(load)
</script>

<style scoped>
.dunning-page {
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
</style>
