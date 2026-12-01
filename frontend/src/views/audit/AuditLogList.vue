<template>
  <div class="audit-page">
    <div class="page-head">
      <div>
        <div class="eyebrow">{{ platform ? 'PLATFORM AUDIT' : 'TEAM AUDIT' }}</div>
        <h1>{{ platform ? '平台审计' : '团队审计' }}</h1>
        <p>日志只追加、不修改、不删除；导出取证需要二次确认，且会记录导出人。</p>
      </div>
      <div class="page-actions">
        <el-button type="primary" @click="exportLogs">导出取证</el-button>
      </div>
    </div>

    <el-card shadow="never">
      <div class="filters">
        <el-select v-model="query.logType" placeholder="全部类型" clearable style="width: 140px" @change="reload">
          <el-option v-for="(label, code) in LOG_TYPE" :key="code" :label="label" :value="code" />
        </el-select>
        <el-select v-model="query.actorType" placeholder="全部主体" clearable style="width: 140px" @change="reload">
          <el-option v-for="(label, code) in ACTOR_TYPE" :key="code" :label="label" :value="code" />
        </el-select>
        <el-input
          v-model="query.action"
          placeholder="动作码，如 REFUND_APPROVE"
          clearable
          style="width: 220px"
          @change="reload"
        />
        <el-date-picker
          v-model="range"
          type="datetimerange"
          range-separator="至"
          start-placeholder="开始时间"
          end-placeholder="结束时间"
          value-format="YYYY-MM-DD HH:mm:ss"
          style="width: 380px"
          @change="onRangeChange"
        />
        <el-button @click="reload">查询</el-button>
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
        <el-table-column label="时间" width="170">
          <template #default="{ row }">{{ row.createTime?.replace('T', ' ').slice(0, 19) }}</template>
        </el-table-column>
        <el-table-column label="类型" width="110">
          <template #default="{ row }">
            <el-tag size="small" :type="row.logType === 'SECURITY' ? 'danger' : 'info'">
              {{ LOG_TYPE[row.logType] || row.logType }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="platform" label="租户" width="90">
          <template #default="{ row }">{{ row.tenantId || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作人" width="130">
          <template #default="{ row }">
            {{ ACTOR_TYPE[row.actorType] || row.actorType }}
            <span v-if="row.actorId" class="muted">#{{ row.actorId }}</span>
          </template>
        </el-table-column>
        <el-table-column label="动作" min-width="160">
          <template #default="{ row }"><span class="mono">{{ row.action }}</span></template>
        </el-table-column>
        <el-table-column label="对象" min-width="140">
          <template #default="{ row }">
            <span v-if="row.objectType">{{ row.objectType }}<span class="muted">#{{ row.objectId }}</span></span>
            <span v-else class="muted">-</span>
          </template>
        </el-table-column>
        <el-table-column label="结果" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.result === 'SUCCESS' ? 'success' : 'danger'">
              {{ row.result === 'SUCCESS' ? '成功' : '失败' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="说明" min-width="220" show-overflow-tooltip />
        <el-table-column label="IP" width="130">
          <template #default="{ row }"><span class="muted">{{ row.ip || '-' }}</span></template>
        </el-table-column>
      </AppTable>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import AppTable from '@/components/AppTable.vue'
import { ACTOR_TYPE, auditApi, LOG_TYPE, type OperationLogVO } from '@/api/audit'
import { HttpError } from '@/api/http'

/**
 * 审计检索（租户 / 平台共用）。
 *
 * 同一个组件两种数据范围：平台版多一列"租户"，接口与权限不同。
 * 用 props 区分而不是复制两份：日志展示逻辑完全一致，分叉只会让两边慢慢走偏。
 */
const props = withDefaults(defineProps<{ platform?: boolean }>(), { platform: false })
const router = useRouter()

const loading = ref(false)
const rows = ref<OperationLogVO[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const range = ref<[string, string] | null>(null)
const query = reactive<{ logType?: string; actorType?: string; action?: string; from?: string; to?: string }>({})

async function load() {
  loading.value = true
  try {
    const params = { ...query, page: page.value, size: size.value }
    const result = props.platform
      ? await auditApi.platformList(params)
      : await auditApi.list(params)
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

function onRangeChange(value: [string, string] | null) {
  query.from = value?.[0]
  query.to = value?.[1]
  reload()
}

async function exportLogs() {
  try {
    // 二次确认不是形式主义：审计日志包含全租户操作痕迹，导出等于把敏感数据带走
    await ElMessageBox.confirm(
      '导出文件包含操作人、IP 与业务对象标识，请妥善保管。导出动作本身也会被记入审计。确认导出？',
      '导出审计取证',
      { type: 'warning', confirmButtonText: '确认导出' }
    )
    const task = props.platform ? await auditApi.exportPlatform() : await auditApi.exportTenant()
    ElMessage.success(`导出任务 ${task.taskNo} 已提交，完成后可在导出中心下载`)
    router.push('/exports')
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') {
      ElMessage.error((e as HttpError).message)
    }
  }
}

onMounted(load)
</script>

<style scoped>
.audit-page {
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
.filters {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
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
