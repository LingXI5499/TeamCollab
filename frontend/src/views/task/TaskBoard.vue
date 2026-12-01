<template>
  <div class="task-board">
    <header class="head">
      <div>
        <p class="eyebrow">MY TASKS</p>
        <h1>我的任务</h1>
        <p class="sub">跨项目汇总，默认按截止日期排序；逾期任务标红</p>
      </div>
      <div class="head-stat">
        <span>待我验收</span>
        <strong>{{ verifyCount }}</strong>
      </div>
    </header>

    <section class="toolbar">
      <el-radio-group v-model="tab" @change="load">
        <el-radio-button value="">全部</el-radio-button>
        <el-radio-button value="DOING">进行中</el-radio-button>
        <el-radio-button value="SUBMITTED">待验收</el-radio-button>
        <el-radio-button value="DONE">已完成</el-radio-button>
        <el-radio-button value="OVERDUE">逾期</el-radio-button>
      </el-radio-group>
      <el-checkbox v-model="onlyOverdue" class="overdue-check" @change="load">
        只看逾期
      </el-checkbox>
      <span class="count">{{ rows.length }} 条</span>
    </section>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false">
      <template #default>
        <el-button size="small" @click="load">重试</el-button>
      </template>
    </el-alert>

    <el-table
      v-loading="loading"
      :data="rows"
      row-key="id"
      class="table"
      empty-text="这个分类下没有任务"
    >
      <el-table-column label="任务" min-width="260">
        <template #default="{ row }">
          <div class="task-title">{{ row.taskTitle }}</div>
          <span class="task-no">{{ row.taskNo }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="projectName" label="项目" width="150" show-overflow-tooltip />
      <el-table-column prop="phaseName" label="阶段" width="100" />
      <el-table-column label="优先级" width="86">
        <template #default="{ row }">
          <el-tag size="small" :type="priorityMeta(row.priority).type" effect="plain">
            {{ priorityMeta(row.priority).label }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="92">
        <template #default="{ row }">
          <el-tag size="small" :type="statusMeta(row.status).type">
            {{ statusMeta(row.status).label }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="截止" width="112">
        <template #default="{ row }">
          <span :class="{ overdue: isOverdue(row) }">{{ row.dueDate || '-' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="工时" width="96" align="right">
        <template #default="{ row }">
          <span class="mono">{{ row.actualHours ?? 0 }} / {{ row.estimateHours ?? 0 }} h</span>
        </template>
      </el-table-column>
      <el-table-column prop="verifierName" label="验收人" width="90" />
    </el-table>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { taskApi, type TaskData } from '@/api'
import { HttpError } from '@/api/http'

/**
 * 我的任务：一次只查一种状态，避免前端全量拉取再过滤。
 * 「逾期」是后端过滤条件（overdue=true），不是前端按日期猜。
 */
const tab = ref('')
const onlyOverdue = ref(false)
const loading = ref(true)
const error = ref('')
const rows = ref<TaskData[]>([])
const verifyCount = ref(0)

const PRIORITY_META: Record<string, { label: string; type: 'info' | 'warning' | 'danger' | 'success' }> = {
  LOW: { label: '低', type: 'info' },
  NORMAL: { label: '普通', type: 'success' },
  HIGH: { label: '高', type: 'warning' },
  URGENT: { label: '紧急', type: 'danger' }
}

const STATUS_META: Record<string, { label: string; type: 'info' | 'warning' | 'danger' | 'success' | 'primary' }> = {
  TODO: { label: '待开始', type: 'info' },
  DOING: { label: '进行中', type: 'primary' },
  BLOCKED: { label: '受阻', type: 'danger' },
  SUBMITTED: { label: '待验收', type: 'warning' },
  DONE: { label: '已完成', type: 'success' },
  REJECTED: { label: '已驳回', type: 'danger' },
  REOPENED: { label: '重新打开', type: 'warning' }
}

function priorityMeta(value: string) {
  return PRIORITY_META[value] || { label: value, type: 'info' as const }
}

function statusMeta(value: string) {
  return STATUS_META[value] || { label: value, type: 'info' as const }
}

function todayLocal() {
  const now = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`
}

function isOverdue(row: TaskData) {
  if (!row.dueDate || row.status === 'DONE') return false
  return row.dueDate < todayLocal()
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const params: Record<string, unknown> = {}
    if (tab.value === 'OVERDUE') {
      params.overdue = true
    } else if (tab.value) {
      params.status = tab.value
    }
    if (onlyOverdue.value) params.overdue = true
    const [list, verifications] = await Promise.all([
      taskApi.mine(params),
      taskApi.toVerify().catch(() => [])
    ])
    rows.value = ((list as TaskData[]) || []).slice().sort((a, b) =>
      (a.dueDate || '9999').localeCompare(b.dueDate || '9999')
    )
    verifyCount.value = Array.isArray(verifications) ? verifications.length : 0
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '任务加载失败'
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.task-board {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
}
.eyebrow {
  margin: 0 0 6px;
  color: var(--tc-text-muted);
  font-size: 10px;
  letter-spacing: 0.14em;
}
.head h1 {
  margin: 0;
  font-size: 24px;
  font-weight: 600;
}
.sub {
  margin: 6px 0 0;
  color: var(--tc-text-secondary);
  font-size: 12px;
}
.head-stat {
  display: flex;
  align-items: baseline;
  gap: 8px;
  color: var(--tc-text-secondary);
  font-size: 12px;
}
.head-stat strong {
  color: var(--tc-warning);
  font-size: 22px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}
.toolbar {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 10px 14px;
  border: 1px solid var(--tc-border);
  border-radius: 8px;
  background: var(--tc-surface);
}
.overdue-check {
  font-size: 12px;
}
.count {
  margin-left: auto;
  color: var(--tc-text-muted);
  font-size: 11px;
}
.table {
  border: 1px solid var(--tc-border);
  border-radius: 8px;
}
.task-title {
  font-size: 13px;
  font-weight: 500;
}
.task-no {
  color: var(--tc-text-muted);
  font-family: Consolas, monospace;
  font-size: 10px;
}
.overdue {
  color: var(--tc-danger);
  font-weight: 600;
}
</style>
