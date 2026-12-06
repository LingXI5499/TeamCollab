<template>
  <div v-loading="loading" class="kanban-board">
    <div v-for="column in data?.columns || []" :key="column.status" class="kanban-column">
      <div class="column-header">
        <div class="flex-center">
          <span class="dot" :class="'dot-' + column.status.toLowerCase()"></span>
          <span class="column-title">{{ column.label }}</span>
        </div>
        <el-tag size="small" round effect="plain">{{ column.count }}</el-tag>
      </div>
      <div class="column-body">
        <div
          v-for="task in column.tasks"
          :key="task.id"
          class="task-card"
          @click="$emit('open', task)"
        >
          <div class="task-title">{{ task.title }}</div>
          <div class="task-meta">
            <span class="ellipsis">{{ task.projectName || '-' }}</span>
            <StatusTag v-if="task.status" type="task" :status="task.status" />
          </div>
          <div class="task-footer">
            <span class="flex-center">
              <el-icon><User /></el-icon>
              {{ task.assigneeName || '未指派' }}
            </span>
            <span class="flex-center" :class="{ danger: isOverdue(task) }">
              <el-icon><Calendar /></el-icon>
              {{ task.dueDate || '无截止' }}
            </span>
          </div>
        </div>
        <div v-if="!column.tasks?.length" class="column-empty">暂无任务</div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import dayjs from 'dayjs'
import StatusTag from './StatusTag.vue'

defineProps<{ data: any; loading?: boolean }>()
defineEmits<{ (e: 'open', task: any): void }>()

const isOverdue = (task: any) =>
  task.dueDate && task.status !== 'DONE' && task.status !== 'ARCHIVED' && dayjs(task.dueDate).isBefore(dayjs(), 'day')
</script>

<style scoped>
.kanban-board {
  display: grid;
  grid-template-columns: repeat(5, minmax(220px, 1fr));
  gap: 14px;
  overflow-x: auto;
  padding-bottom: 8px;
  min-height: 420px;
}
.kanban-column {
  background: #f8fafc;
  border: 1px solid var(--app-border);
  border-radius: 14px;
  display: flex;
  flex-direction: column;
  min-height: 420px;
}
.column-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 14px 10px;
}
.column-title {
  font-weight: 650;
  font-size: 14px;
}
.dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #94a3b8;
}
.dot-not_started { background: #94a3b8; }
.dot-in_progress { background: #2563eb; }
.dot-overdue { background: #dc2626; }
.dot-done { background: #16a34a; }
.dot-archived { background: #64748b; }
.column-body {
  padding: 0 10px 12px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  overflow-y: auto;
}
.task-card {
  background: #fff;
  border: 1px solid #e8edf5;
  border-radius: 12px;
  padding: 12px;
  cursor: pointer;
  transition: box-shadow 0.18s ease, transform 0.18s ease;
}
.task-card:hover {
  box-shadow: 0 6px 18px rgba(15, 23, 42, 0.08);
  transform: translateY(-1px);
}
.task-title {
  font-size: 13.5px;
  font-weight: 600;
  line-height: 1.45;
  margin-bottom: 8px;
}
.task-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: 12px;
  color: var(--app-muted);
  margin-bottom: 8px;
}
.task-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  color: #94a3b8;
}
.danger {
  color: #dc2626;
}
.column-empty {
  text-align: center;
  color: #b6c0cf;
  font-size: 12px;
  padding: 24px 0;
}
</style>
