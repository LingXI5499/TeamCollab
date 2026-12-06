<template>
  <view class="page-container">
    <!-- 欢迎区域 -->
    <view class="welcome-section">
      <view class="welcome-left">
        <view class="greeting">{{ greeting }}</view>
        <view class="user-name">{{ user?.nickname || '你好' }}</view>
        <view class="company-name">{{ tenant?.name || '团队协作' }}</view>
      </view>
      <view class="welcome-avatar">
        <text>{{ (user?.nickname || 'U').slice(0, 1) }}</text>
      </view>
    </view>

    <!-- 数据概览 -->
    <view class="stats-card">
      <view class="stats-header">
        <text class="stats-title">工作概览</text>
        <text class="stats-date">{{ today }}</text>
      </view>
      <view class="stats-grid">
        <view class="stat-item" @click="navTo('/pages/tasks/index')">
          <view class="stat-icon primary">📋</view>
          <view class="stat-value">{{ overview.myTaskCount || 0 }}</view>
          <view class="stat-label">我的任务</view>
        </view>
        <view class="stat-item">
          <view class="stat-icon success">✓</view>
          <view class="stat-value success">{{ overview.myDoneCount || 0 }}</view>
          <view class="stat-label">已完成</view>
        </view>
        <view class="stat-item">
          <view class="stat-icon danger">⚠</view>
          <view class="stat-value danger">{{ overview.myOverdueCount || 0 }}</view>
          <view class="stat-label">逾期</view>
        </view>
        <view class="stat-item">
          <view class="stat-icon warning">⏰</view>
          <view class="stat-value">{{ overview.todayDueCount || 0 }}</view>
          <view class="stat-label">今日到期</view>
        </view>
      </view>
    </view>

    <!-- 快捷功能 -->
    <view class="quick-section">
      <view class="section-title">快捷功能</view>
      <view class="quick-grid">
        <view class="quick-item" @click="navTo('/pages/tasks/index')">
          <view class="quick-icon" style="background: linear-gradient(135deg, #3370FF, #5B8FF9)">
            <text class="icon">📋</text>
          </view>
          <view class="quick-label">我的任务</view>
        </view>
        <view class="quick-item" @click="navTo('/pages/projects/index')">
          <view class="quick-icon" style="background: linear-gradient(135deg, #00B42A, #00D6B9)">
            <text class="icon">📁</text>
          </view>
          <view class="quick-label">项目</view>
        </view>
        <view class="quick-item" @click="navTo('/pages/kanban/index')">
          <view class="quick-icon" style="background: linear-gradient(135deg, #FF7D00, #FFAB00)">
            <text class="icon">📊</text>
          </view>
          <view class="quick-label">看板</view>
        </view>
        <view class="quick-item" @click="navTo('/pages/files/index')">
          <view class="quick-icon" style="background: linear-gradient(135deg, #722ED1, #B37FEB)">
            <text class="icon">📂</text>
          </view>
          <view class="quick-label">资料库</view>
        </view>
      </view>
    </view>

    <!-- 待办任务 -->
    <view class="card">
      <view class="flex-between mb-20">
        <view class="card-title">待办任务</view>
        <view class="more-link" @click="navTo('/pages/tasks/index')">
          <text>查看全部</text>
          <text class="arrow">›</text>
        </view>
      </view>
      <view v-if="pendingTasks.length" class="task-list">
        <view
          v-for="task in pendingTasks"
          :key="task.id"
          class="task-item"
          @click="openTask(task)"
        >
          <view class="task-priority" :class="'priority-' + task.priority.toLowerCase()"></view>
          <view class="task-main">
            <view class="task-title">{{ task.title }}</view>
            <view class="task-meta">
              <view class="tag" :class="'tag-' + taskStatusType(task.status)">{{ taskStatusLabel(task.status) }}</view>
              <text class="task-project">{{ task.projectName }}</text>
            </view>
          </view>
          <view class="task-right">
            <view class="task-due" :class="{ overdue: isOverdue(task) }">{{ formatDue(task.dueDate) }}</view>
          </view>
        </view>
      </view>
      <view v-else class="empty-state">暂无待办任务</view>
    </view>

    <!-- 项目进度 -->
    <view class="card">
      <view class="flex-between mb-20">
        <view class="card-title">项目进度</view>
        <view class="more-link" @click="navTo('/pages/projects/index')">
          <text>查看全部</text>
          <text class="arrow">›</text>
        </view>
      </view>
      <view v-if="projects.length" class="project-list">
        <view v-for="project in projects" :key="project.projectId" class="project-item">
          <view class="project-header">
            <view class="project-name">{{ project.projectName }}</view>
            <view class="project-percent" :class="{ danger: project.overdue > 0 }">{{ project.progress }}%</view>
          </view>
          <view class="progress-bar">
            <view
              class="progress-fill"
              :style="{ width: project.progress + '%', background: project.overdue > 0 ? '#F53F3F' : 'linear-gradient(90deg, #3370FF, #5B8FF9)' }"
            ></view>
          </view>
          <view class="project-meta">
            <text>{{ project.done }} / {{ project.total }} 已完成</text>
            <text v-if="project.overdue > 0" class="overdue-count">{{ project.overdue }} 逾期</text>
          </view>
        </view>
      </view>
      <view v-else class="empty-state">暂无项目</view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { tenantApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import { taskStatusLabel, taskStatusType, isOverdue } from '@/utils/format'
import dayjs from 'dayjs'

const auth = useAuthStore()
const user = ref<any>(auth.user)
const tenant = ref<any>({})
const overview = ref<any>({})
const pendingTasks = ref<any[]>([])
const projects = ref<any[]>([])

const greeting = computed(() => {
  const hour = dayjs().hour()
  if (hour < 6) return '夜深了'
  if (hour < 9) return '早上好'
  if (hour < 12) return '上午好'
  if (hour < 14) return '中午好'
  if (hour < 18) return '下午好'
  return '晚上好'
})

const today = computed(() => dayjs().format('MM月DD日'))

const navTo = (url: string) => uni.navigateTo({ url })
const openTask = (task: any) => uni.navigateTo({ url: `/pages/tasks/detail?id=${task.id}` })

const formatDue = (date: string) => {
  if (!date) return '无截止'
  const d = dayjs(date)
  if (d.isSame(dayjs(), 'day')) return '今天'
  if (d.isSame(dayjs().add(1, 'day'), 'day')) return '明天'
  return d.format('MM-DD')
}

const load = async () => {
  try {
    const [overviewData, tenantData, taskData] = await Promise.all([
      tenantApi.statsOverview(),
      tenantApi.current(),
      tenantApi.myTasks({ page: 1, size: 5 })
    ])
    overview.value = overviewData
    tenant.value = tenantData.tenant || {}
    projects.value = overviewData.projects || []
    pendingTasks.value = (taskData.list || []).filter((t: any) => t.status !== 'DONE' && t.status !== 'ARCHIVED')
  } catch (e) {
    console.error(e)
  }
}

onShow(() => {
  user.value = auth.user
  load()
})
</script>

<style lang="scss" scoped>
.welcome-section {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 40rpx 0 32rpx;
}

.welcome-left {
  flex: 1;
}

.greeting {
  font-size: 24rpx;
  color: #86909C;
  margin-bottom: 8rpx;
}

.user-name {
  font-size: 44rpx;
  font-weight: 700;
  color: #1D2129;
  letter-spacing: -0.02em;
  margin-bottom: 8rpx;
}

.company-name {
  font-size: 26rpx;
  color: #4E5969;
}

.welcome-avatar {
  width: 100rpx;
  height: 100rpx;
  border-radius: 50%;
  background: linear-gradient(135deg, #3370FF, #5B8FF9);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 40rpx;
  font-weight: 700;
  color: #fff;
  box-shadow: 0 12rpx 32rpx rgba(51, 112, 255, 0.3);
}

.stats-card {
  background: #fff;
  border-radius: 24rpx;
  padding: 32rpx;
  margin-bottom: 24rpx;
  box-shadow: 0 8rpx 32rpx rgba(0, 0, 0, 0.06);
}

.stats-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 32rpx;
}

.stats-title {
  font-size: 30rpx;
  font-weight: 700;
  color: #1D2129;
}

.stats-date {
  font-size: 24rpx;
  color: #86909C;
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 20rpx;
}

.stat-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12rpx;
}

.stat-icon {
  width: 72rpx;
  height: 72rpx;
  border-radius: 20rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 32rpx;
  font-weight: 700;
  &.primary { background: #F0F5FF; color: #3370FF; }
  &.success { background: #E8FFEA; color: #00B42A; }
  &.warning { background: #FFF7E8; color: #FF7D00; }
  &.danger { background: #FFECE8; color: #F53F3F; }
}

.stat-value {
  font-size: 40rpx;
  font-weight: 750;
  color: #1D2129;
  &.success { color: #00B42A; }
  &.danger { color: #F53F3F; }
}

.stat-label {
  font-size: 22rpx;
  color: #86909C;
}

.quick-section {
  margin-bottom: 24rpx;
}

.section-title {
  font-size: 30rpx;
  font-weight: 700;
  color: #1D2129;
  margin-bottom: 20rpx;
  padding-left: 8rpx;
}

.quick-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 20rpx;
}

.quick-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 16rpx;
}

.quick-icon {
  width: 96rpx;
  height: 96rpx;
  border-radius: 28rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 8rpx 24rpx rgba(0, 0, 0, 0.12);
  .icon {
    font-size: 40rpx;
  }
}

.quick-label {
  font-size: 24rpx;
  color: #4E5969;
  font-weight: 500;
}

.more-link {
  display: flex;
  align-items: center;
  gap: 4rpx;
  font-size: 24rpx;
  color: #3370FF;
  .arrow {
    font-size: 32rpx;
  }
}

.task-list {
  display: flex;
  flex-direction: column;
  gap: 20rpx;
}

.task-item {
  display: flex;
  align-items: center;
  gap: 20rpx;
  padding: 24rpx;
  background: #F7F8FA;
  border-radius: 16rpx;
}

.task-priority {
  width: 6rpx;
  height: 60rpx;
  border-radius: 999rpx;
  flex-shrink: 0;
  &.priority-high { background: #F53F3F; }
  &.priority-medium { background: #FF7D00; }
  &.priority-low { background: #86909C; }
}

.task-main {
  flex: 1;
  min-width: 0;
}

.task-title {
  font-size: 28rpx;
  font-weight: 600;
  color: #1D2129;
  margin-bottom: 12rpx;
  line-height: 1.4;
}

.task-meta {
  display: flex;
  align-items: center;
  gap: 12rpx;
  flex-wrap: wrap;
}

.task-project {
  font-size: 22rpx;
  color: #86909C;
}

.task-right {
  flex-shrink: 0;
}

.task-due {
  font-size: 24rpx;
  color: #86909C;
  &.overdue {
    color: #F53F3F;
    font-weight: 600;
  }
}

.project-list {
  display: flex;
  flex-direction: column;
  gap: 28rpx;
}

.project-item {
  display: flex;
  flex-direction: column;
  gap: 12rpx;
}

.project-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.project-name {
  font-size: 28rpx;
  font-weight: 600;
  color: #1D2129;
}

.project-percent {
  font-size: 28rpx;
  font-weight: 700;
  color: #3370FF;
  &.danger {
    color: #F53F3F;
  }
}

.progress-bar {
  height: 12rpx;
  border-radius: 999rpx;
  background: #E5E6EB;
  overflow: hidden;
}

.progress-fill {
  height: 100%;
  border-radius: 999rpx;
}

.project-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 22rpx;
  color: #86909C;
}

.overdue-count {
  color: #F53F3F;
  font-weight: 500;
}
</style>
