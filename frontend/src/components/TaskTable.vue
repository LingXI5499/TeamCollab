<template>
  <el-table v-loading="loading" :data="tasks" style="width: 100%" @row-click="$emit('open', $event)">
    <el-table-column prop="title" label="任务" min-width="240">
      <template #default="{ row }">
        <div class="task-title">{{ row.title }}</div>
        <div class="tiny muted ellipsis">{{ row.description || '暂无描述' }}</div>
      </template>
    </el-table-column>
    <el-table-column v-if="showProject" prop="projectName" label="项目" min-width="140" show-overflow-tooltip />
    <el-table-column prop="assigneeName" label="负责人" width="110">
      <template #default="{ row }">{{ row.assigneeName || '未指派' }}</template>
    </el-table-column>
    <el-table-column prop="priority" label="优先级" width="90">
      <template #default="{ row }">
        <el-tag :type="priorityType(row.priority)" effect="light" size="small">
          {{ priorityLabel(row.priority) }}
        </el-tag>
      </template>
    </el-table-column>
    <el-table-column prop="status" label="状态" width="100">
      <template #default="{ row }"><StatusTag type="task" :status="row.status" /></template>
    </el-table-column>
    <el-table-column prop="dueDate" label="截止日期" width="120">
      <template #default="{ row }">
        <span :class="{ danger: isOverdue(row) }">{{ row.dueDate || '-' }}</span>
      </template>
    </el-table-column>
    <el-table-column v-if="showActions" label="操作" width="220" fixed="right">
      <template #default="{ row }">
        <el-button link type="primary" @click.stop="$emit('open', row)">详情</el-button>
        <el-button
          v-if="row.status === 'NOT_STARTED' || row.status === 'OVERDUE'"
          link
          type="primary"
          @click.stop="act(row, 'start')"
        >启动</el-button>
        <el-button
          v-if="row.status === 'IN_PROGRESS' || row.status === 'OVERDUE'"
          link
          type="success"
          @click.stop="act(row, 'complete')"
        >完成</el-button>
        <el-button
          v-if="row.status === 'DONE' || row.status === 'OVERDUE'"
          link
          @click.stop="act(row, 'archive')"
        >归档</el-button>
      </template>
    </el-table-column>
  </el-table>
</template>

<script setup lang="ts">
import dayjs from 'dayjs'
import { ElMessage } from 'element-plus'
import StatusTag from './StatusTag.vue'
import { tenantApi } from '@/api'

withDefaults(defineProps<{
  tasks: any[]
  loading?: boolean
  showProject?: boolean
  showActions?: boolean
}>(), { loading: false, showProject: true, showActions: true })

const emit = defineEmits<{ (e: 'refresh'): void; (e: 'open', task: any): void }>()

const priorityLabel = (p: string) => ({ HIGH: '高', MEDIUM: '中', LOW: '低' }[p] || p || '中')
const priorityType = (p: string) => ({ HIGH: 'danger', MEDIUM: 'warning', LOW: 'info' }[p] || 'info')
const isOverdue = (task: any) =>
  task.dueDate && task.status !== 'DONE' && task.status !== 'ARCHIVED' && dayjs(task.dueDate).isBefore(dayjs(), 'day')

const act = async (row: any, action: 'start' | 'complete' | 'archive') => {
  const api = action === 'start' ? tenantApi.startTask : action === 'complete' ? tenantApi.completeTask : tenantApi.archiveTask
  await api(row.id)
  ElMessage.success(action === 'start' ? '任务已启动' : action === 'complete' ? '任务已完成' : '任务已归档')
  emit('refresh')
}
</script>

<style scoped>
.task-title {
  font-weight: 600;
  font-size: 13.5px;
  margin-bottom: 2px;
}
.danger {
  color: #dc2626;
}
:deep(.el-table__row) {
  cursor: pointer;
}
</style>
