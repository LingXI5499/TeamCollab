<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h2>看板</h2>
        <p>按日 / 周 / 月 / 季度 / 年查看任务视图</p>
      </div>
      <div class="flex-center">
        <el-radio-group v-model="scope" @change="load">
          <el-radio-button value="DAY">日</el-radio-button>
          <el-radio-button value="WEEK">周</el-radio-button>
          <el-radio-button value="MONTH">月</el-radio-button>
          <el-radio-button value="QUARTER">季度</el-radio-button>
          <el-radio-button value="YEAR">年</el-radio-button>
        </el-radio-group>
      </div>
    </div>

    <div class="card card-pad">
      <div class="flex-between" style="margin-bottom: 16px; flex-wrap: wrap; gap: 10px">
        <div class="flex-center">
          <el-radio-group v-model="mode" @change="load">
            <el-radio-button value="my">我的任务</el-radio-button>
            <el-radio-button value="all">团队任务</el-radio-button>
          </el-radio-group>
          <el-select v-if="mode === 'all'" v-model="projectId" placeholder="全部项目" clearable filterable style="width: 200px" @change="load">
            <el-option v-for="project in projects" :key="project.id" :label="project.name" :value="project.id" />
          </el-select>
        </div>
        <div class="flex-center">
          <el-date-picker v-model="date" type="date" value-format="YYYY-MM-DD" placeholder="选择基准日期" @change="load" />
          <div class="range-tip tiny muted">
            {{ data?.startDate || '-' }} ~ {{ data?.endDate || '-' }}
          </div>
        </div>
      </div>

      <div class="kanban-summary">
        <div class="summary-item"><span>{{ data?.total || 0 }}</span><em>任务总数</em></div>
        <div class="summary-item done"><span>{{ data?.done || 0 }}</span><em>已完成</em></div>
        <div class="summary-item overdue"><span>{{ data?.overdue || 0 }}</span><em>已逾期</em></div>
        <div class="summary-item running"><span>{{ running }}</span><em>进行中</em></div>
      </div>

      <KanbanBoard :data="data" :loading="loading" @open="openTask" />
    </div>

    <TaskDetailDrawer v-model="detailVisible" :task-id="currentTaskId" @refresh="load" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import dayjs from 'dayjs'
import { tenantApi } from '@/api'
import KanbanBoard from '@/components/KanbanBoard.vue'
import TaskDetailDrawer from '@/components/TaskDetailDrawer.vue'

const scope = ref('WEEK')
const mode = ref<'my' | 'all'>('my')
const date = ref(dayjs().format('YYYY-MM-DD'))
const projectId = ref<number | null>(null)
const projects = ref<any[]>([])
const data = ref<any>(null)
const loading = ref(false)
const detailVisible = ref(false)
const currentTaskId = ref<number>()

const running = computed(() => {
  const column = (data.value?.columns || []).find((c: any) => c.status === 'IN_PROGRESS')
  return column?.count || 0
})

const load = async () => {
  loading.value = true
  try {
    if (mode.value === 'my') {
      data.value = await tenantApi.myKanban({ scope: scope.value, date: date.value })
    } else {
      data.value = await tenantApi.kanban({
        scope: scope.value,
        date: date.value,
        projectId: projectId.value || undefined
      })
    }
  } finally {
    loading.value = false
  }
}

const openTask = (task: any) => {
  currentTaskId.value = task.id
  detailVisible.value = true
}

onMounted(async () => {
  projects.value = await tenantApi.projects({})
  await load()
})
</script>

<style scoped>
.range-tip {
  background: #f8fafc;
  border-radius: 8px;
  padding: 6px 10px;
}
.kanban-summary {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 16px;
}
.summary-item {
  background: #f8fafc;
  border-radius: 12px;
  padding: 12px 16px;
  display: flex;
  flex-direction: column;
}
.summary-item span {
  font-size: 22px;
  font-weight: 750;
}
.summary-item em {
  font-style: normal;
  font-size: 12px;
  color: var(--app-muted);
}
.summary-item.done span {
  color: #16a34a;
}
.summary-item.overdue span {
  color: #dc2626;
}
.summary-item.running span {
  color: #2563eb;
}
@media (max-width: 800px) {
  .kanban-summary {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
