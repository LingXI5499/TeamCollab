<template>
  <div class="export-page">
    <div class="page-head">
      <div>
        <div class="eyebrow">EXPORT CENTER</div>
        <h1>导出中心</h1>
        <p>导出是异步任务：提交后由后台生成，完成会发站内信；文件保留 7 天，下载链接 5 分钟内有效。</p>
      </div>
      <div class="page-actions">
        <el-tag v-if="hasRunning" type="warning" size="small">有任务正在生成，每秒自动刷新</el-tag>
        <el-button @click="load">刷新</el-button>
      </div>
    </div>

    <el-card shadow="never">
      <AppTable
        :data="rows"
        :total="total"
        v-model:page="page"
        v-model:size="size"
        :loading="loading"
        @update:page="load"
        @update:size="load"
      >
        <el-table-column label="任务号" min-width="180">
          <template #default="{ row }"><span class="mono">{{ row.taskNo }}</span></template>
        </el-table-column>
        <el-table-column label="类型" width="130">
          <template #default="{ row }">{{ EXPORT_TYPE[row.exportType] || row.exportType }}</template>
        </el-table-column>
        <el-table-column label="格式" width="80">
          <template #default="{ row }">{{ row.format }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag size="small" :type="(EXPORT_STATUS[row.status] || EXPORT_STATUS.PENDING).type">
              {{ (EXPORT_STATUS[row.status] || EXPORT_STATUS.PENDING).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="数据量" width="110" align="right">
          <template #default="{ row }">
            <span v-if="row.rowCount">{{ row.rowCount }} 行</span>
            <span v-else class="muted">-</span>
          </template>
        </el-table-column>
        <el-table-column label="文件大小" width="110" align="right">
          <template #default="{ row }">{{ row.fileSize ? humanSize(row.fileSize) : '-' }}</template>
        </el-table-column>
        <el-table-column label="提交时间" min-width="160">
          <template #default="{ row }">{{ row.requestedAt?.replace('T', ' ').slice(0, 16) }}</template>
        </el-table-column>
        <el-table-column label="过期时间" min-width="160">
          <template #default="{ row }">
            <span :class="{ warn: isExpiringSoon(row.expireAt) }">
              {{ row.expireAt ? row.expireAt.replace('T', ' ').slice(0, 16) : '-' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 'SUCCESS'" link type="primary" @click="download(row)">下载</el-button>
            <el-button v-if="row.status === 'FAILED'" link type="danger" @click="showError(row)">失败原因</el-button>
            <span v-if="row.status === 'PENDING' || row.status === 'RUNNING'" class="muted">生成中…</span>
          </template>
        </el-table-column>
      </AppTable>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { ElMessageBox, ElMessage } from 'element-plus'
import AppTable from '@/components/AppTable.vue'
import { EXPORT_STATUS, EXPORT_TYPE, exportApi } from '@/api/audit'
import { HttpError } from '@/api/http'
import type { ExportTaskVO } from '@/types/billing'

/**
 * 导出中心。
 *
 * 为什么轮询而不接 WS：导出是低频操作，一轮导出顶多几次状态变化；
 * 为它单独做一条推送通道不划算。轮询只在"有任务在跑"时开启，跑完自动停。
 */
const loading = ref(false)
const rows = ref<ExportTaskVO[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
let timer: number | undefined

const hasRunning = computed(() =>
  rows.value.some((r) => r.status === 'PENDING' || r.status === 'RUNNING')
)

async function load() {
  loading.value = true
  try {
    const result = await exportApi.list({ page: page.value, size: size.value })
    rows.value = result.items
    total.value = result.total
    syncPolling()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    loading.value = false
  }
}

// 有任务在跑就每秒刷一次；全部结束就停，避免空轮询
function syncPolling() {
  if (hasRunning.value && !timer) {
    timer = window.setInterval(() => void load(), 3000)
  } else if (!hasRunning.value && timer) {
    window.clearInterval(timer)
    timer = undefined
  }
}

async function download(row: ExportTaskVO) {
  try {
    const { url } = await exportApi.downloadUrl(row.id)
    window.open(url, '_blank')
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  }
}

async function showError(row: ExportTaskVO) {
  await ElMessageBox.alert(row.errorMsg || '未知错误', `导出失败 · ${row.taskNo}`, { type: 'error' })
}

// 3 天内过期标黄，提醒及时下载
function isExpiringSoon(expireAt?: string): boolean {
  if (!expireAt) return false
  const diff = new Date(expireAt).getTime() - Date.now()
  return diff > 0 && diff < 3 * 24 * 3600 * 1000
}

function humanSize(bytes: number): string {
  const units = ['B', 'KB', 'MB', 'GB']
  let value = bytes
  let index = 0
  while (value >= 1024 && index < units.length - 1) {
    value /= 1024
    index += 1
  }
  return `${value.toFixed(index === 0 ? 0 : 1)} ${units[index]}`
}

onMounted(load)
onUnmounted(() => {
  if (timer) window.clearInterval(timer)
})
</script>

<style scoped>
.export-page {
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
  gap: 10px;
}
.mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
}
.muted {
  color: var(--tc-text-muted);
  font-size: 12px;
}
.warn {
  color: var(--tc-warning);
  font-weight: 600;
}
</style>
