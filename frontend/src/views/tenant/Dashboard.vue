<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h2>工作台</h2>
        <p>今天的工作重点、项目进度与团队动态</p>
      </div>
      <div class="flex-center">
        <el-tag v-if="auth.user?.tenantStatus" effect="plain" round size="small">
          {{ auth.user.tenantStatus === 'TRIAL' ? '试用中' : auth.user.tenantStatus === 'ACTIVE' ? '正式租户' : auth.user.tenantStatus === 'EXPIRED' ? '已过期' : '已停用' }}
        </el-tag>
        <el-button type="primary" @click="$router.push('/app/tasks')">查看我的任务</el-button>
      </div>
    </div>

    <div class="grid-4">
      <StatCard label="我的任务" :value="overview.myTaskCount || 0" icon="List" color="#2563eb" hint="指派给我或协作中" />
      <StatCard label="已完成" :value="overview.myDoneCount || 0" icon="CircleCheck" color="#16a34a" hint="我的累计完成" />
      <StatCard label="逾期任务" :value="overview.myOverdueCount || 0" icon="Warning" color="#dc2626" hint="需要尽快处理" />
      <StatCard label="今日到期" :value="overview.todayDueCount || 0" icon="AlarmClock" color="#d97706" hint="今天截止的任务" />
    </div>

    <div class="grid-2">
      <div class="card card-pad">
        <div class="card-title">
          <span>项目进度</span>
          <el-button link type="primary" @click="$router.push('/app/projects')">全部项目</el-button>
        </div>
        <div class="project-list">
          <div v-for="item in overview.projects || []" :key="item.projectId" class="project-row">
            <div class="flex-between">
              <span class="project-name">{{ item.projectName }}</span>
              <span class="tiny muted">{{ item.done }} / {{ item.total }} 已完成</span>
            </div>
            <el-progress :percentage="item.progress" :stroke-width="8" :color="progressColor(item)" />
          </div>
          <el-empty v-if="!overview.projects?.length" description="暂无项目" :image-size="70" />
        </div>
      </div>

      <div class="card card-pad">
        <div class="card-title">
          <span>订阅信息</span>
          <el-button link type="primary" @click="$router.push('/app/billing')">套餐管理</el-button>
        </div>
        <div v-if="overview.subscription" class="sub-box">
          <div class="flex-between">
            <div>
              <div class="sub-package">{{ overview.subscription.packageName || (overview.subscription.status === 'TRIAL' ? '试用版' : '已开通套餐') }}</div>
              <div class="tiny muted">{{ overview.subscription.startAt }} ~ {{ overview.subscription.endAt }}</div>
            </div>
            <StatusTag type="subscription" :status="overview.subscription.status" />
          </div>
          <div class="sub-limits">
            <div><span>{{ auth.user?.seatLimit || overview.subscription.seatLimit }}</span><em>成员上限</em></div>
            <div><span>{{ auth.user?.projectLimit || overview.subscription.projectLimit }}</span><em>项目上限</em></div>
            <div><span>{{ overview.memberCount || 0 }}</span><em>当前成员</em></div>
          </div>
        </div>
        <el-empty v-else description="暂无订阅信息" :image-size="70" />
      </div>
    </div>

    <div class="card card-pad">
      <div class="card-title">
        <span>待办任务</span>
        <el-button link type="primary" @click="$router.push('/app/tasks')">更多</el-button>
      </div>
      <TaskTable :tasks="pendingTasks" :loading="loading" :show-actions="false" @open="openTask" />
    </div>

    <el-drawer v-model="taskVisible" title="任务详情" size="480px">
      <div v-if="currentTask" class="stack">
        <div class="task-detail-title">{{ currentTask.title }}</div>
        <div class="flex-center">
          <StatusTag type="task" :status="currentTask.status" />
          <el-tag size="small" effect="plain">{{ priorityLabel(currentTask.priority) }}</el-tag>
          <span class="tiny muted">{{ currentTask.projectName }}</span>
        </div>
        <div class="detail-grid">
          <div class="detail-item"><span>负责人</span><b>{{ currentTask.assigneeName || '未指派' }}</b></div>
          <div class="detail-item"><span>截止日期</span><b>{{ currentTask.dueDate || '-' }}</b></div>
          <div class="detail-item"><span>开始日期</span><b>{{ currentTask.startDate || '-' }}</b></div>
          <div class="detail-item"><span>创建人</span><b>{{ currentTask.creatorName || '-' }}</b></div>
        </div>
        <div>
          <div class="tiny muted" style="margin-bottom: 6px">任务描述</div>
          <div class="task-desc">{{ currentTask.description || '暂无描述' }}</div>
        </div>
        <div class="flex-center">
          <el-button v-if="currentTask.status === 'NOT_STARTED' || currentTask.status === 'OVERDUE'" type="primary" @click="act('start')">启动任务</el-button>
          <el-button v-if="currentTask.status === 'IN_PROGRESS' || currentTask.status === 'OVERDUE'" type="success" @click="act('complete')">完成任务</el-button>
          <el-button v-if="currentTask.status === 'DONE' || currentTask.status === 'OVERDUE'" @click="act('archive')">归档</el-button>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { tenantApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import StatCard from '@/components/StatCard.vue'
import TaskTable from '@/components/TaskTable.vue'
import StatusTag from '@/components/StatusTag.vue'

const auth = useAuthStore()
const overview = ref<any>({})
const pendingTasks = ref<any[]>([])
const loading = ref(false)
const taskVisible = ref(false)
const currentTask = ref<any>(null)

const priorityLabel = (p: string) => ({ HIGH: '高优先级', MEDIUM: '中优先级', LOW: '低优先级' }[p] || '中优先级')
const progressColor = (item: any) =>
  item.overdue > 0 ? '#dc2626' : item.progress >= 100 ? '#16a34a' : '#2563eb'

const load = async () => {
  loading.value = true
  try {
    overview.value = await tenantApi.statsOverview()
    const data = await tenantApi.myTasks({ page: 1, size: 6 })
    pendingTasks.value = (data.list || []).filter((t: any) => t.status !== 'DONE' && t.status !== 'ARCHIVED')
  } finally {
    loading.value = false
  }
}

const openTask = (task: any) => {
  currentTask.value = task
  taskVisible.value = true
}

const act = async (action: 'start' | 'complete' | 'archive') => {
  const api = action === 'start' ? tenantApi.startTask : action === 'complete' ? tenantApi.completeTask : tenantApi.archiveTask
  await api(currentTask.value.id)
  ElMessage.success('操作成功')
  taskVisible.value = false
  await load()
}

onMounted(load)
</script>

<style scoped>
.project-list {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.project-row {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.project-name {
  font-size: 13.5px;
  font-weight: 600;
}
.sub-box {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.sub-package {
  font-size: 17px;
  font-weight: 700;
}
.sub-limits {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 10px;
}
.sub-limits div {
  background: #f8fafc;
  border-radius: 10px;
  padding: 12px;
  text-align: center;
}
.sub-limits span {
  display: block;
  font-size: 20px;
  font-weight: 750;
}
.sub-limits em {
  font-style: normal;
  font-size: 12px;
  color: var(--app-muted);
}
.task-detail-title {
  font-size: 18px;
  font-weight: 700;
  line-height: 1.4;
}
.detail-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}
.detail-item {
  background: #f8fafc;
  border-radius: 10px;
  padding: 10px 12px;
  display: flex;
  flex-direction: column;
  gap: 4px;
  font-size: 12px;
  color: var(--app-muted);
}
.detail-item b {
  color: #1e293b;
  font-size: 13px;
}
.task-desc {
  background: #f8fafc;
  border-radius: 10px;
  padding: 12px;
  font-size: 13.5px;
  line-height: 1.7;
  white-space: pre-wrap;
}
</style>
