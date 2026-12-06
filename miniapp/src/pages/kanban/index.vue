<template>
  <view class="page-container">
    <!-- 视图切换 -->
    <view class="scope-tabs">
      <view
        v-for="tab in scopeTabs"
        :key="tab.value"
        class="scope-tab"
        :class="{ active: scope === tab.value }"
        @click="changeScope(tab.value)"
      >
        {{ tab.label }}
      </view>
    </view>

    <!-- 日期选择 -->
    <view class="date-section">
      <picker mode="date" :value="date" @change="onDateChange">
        <view class="date-picker">
          <text class="date-icon">📅</text>
          <text>{{ date }}</text>
        </view>
      </picker>
      <view class="date-range">{{ data?.startDate || '-' }} ~ {{ data?.endDate || '-' }}</view>
    </view>

    <!-- 统计 -->
    <view class="stats-row">
      <view class="stat-item">
        <view class="stat-value">{{ data?.total || 0 }}</view>
        <view class="stat-label">任务总数</view>
      </view>
      <view class="stat-item">
        <view class="stat-value success">{{ data?.done || 0 }}</view>
        <view class="stat-label">已完成</view>
      </view>
      <view class="stat-item">
        <view class="stat-value danger">{{ data?.overdue || 0 }}</view>
        <view class="stat-label">已逾期</view>
      </view>
    </view>

    <!-- 看板 -->
    <scroll-view scroll-x class="kanban-scroll">
      <view class="kanban-board">
        <view v-for="column in data?.columns || []" :key="column.status" class="kanban-column">
          <view class="column-header">
            <view class="flex-row">
              <view class="dot" :class="'dot-' + column.status.toLowerCase()"></view>
              <view class="column-title">{{ column.label }}</view>
            </view>
            <view class="column-count">{{ column.count }}</view>
          </view>
          <scroll-view scroll-y class="column-body">
            <view
              v-for="task in column.tasks"
              :key="task.id"
              class="task-card"
              @click="openTask(task)"
            >
              <view class="task-title">{{ task.title }}</view>
              <view class="task-meta">
                <view class="task-project">{{ task.projectName || '-' }}</view>
                <view class="tag" :class="'tag-' + taskStatusType(task.status)">{{ taskStatusLabel(task.status) }}</view>
              </view>
              <view class="task-footer">
                <view class="task-assignee">
                  <text class="assignee-icon">👤</text>
                  <text>{{ task.assigneeName || '未指派' }}</text>
                </view>
                <view class="task-due" :class="{ overdue: isOverdue(task) }">{{ task.dueDate || '无截止' }}</view>
              </view>
            </view>
            <view v-if="!column.tasks?.length" class="column-empty">暂无任务</view>
          </scroll-view>
        </view>
      </view>
    </scroll-view>
  </view>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { tenantApi } from '@/api'
import { taskStatusLabel, taskStatusType, isOverdue } from '@/utils/format'
import dayjs from 'dayjs'

const scope = ref('WEEK')
const date = ref(dayjs().format('YYYY-MM-DD'))
const data = ref<any>(null)

const scopeTabs = [
  { label: '日', value: 'DAY' },
  { label: '周', value: 'WEEK' },
  { label: '月', value: 'MONTH' },
  { label: '季', value: 'QUARTER' },
  { label: '年', value: 'YEAR' }
]

const openTask = (task: any) => uni.navigateTo({ url: `/pages/tasks/detail?id=${task.id}` })

const changeScope = (value: string) => {
  scope.value = value
  load()
}

const onDateChange = (e: any) => {
  date.value = e.detail.value
  load()
}

const load = async () => {
  try {
    data.value = await tenantApi.myKanban({ scope: scope.value, date: date.value })
  } catch (e) {
    console.error(e)
  }
}

onShow(load)
</script>

<style lang="scss" scoped>
.scope-tabs {
  display: flex;
  gap: 12rpx;
  margin-bottom: 24rpx;
  background: #fff;
  padding: 8rpx;
  border-radius: 16rpx;
  box-shadow: 0 2rpx 12rpx rgba(0, 0, 0, 0.04);
}

.scope-tab {
  flex: 1;
  text-align: center;
  padding: 20rpx 0;
  font-size: 26rpx;
  color: #4E5969;
  border-radius: 12rpx;
  font-weight: 500;
  &.active {
    background: linear-gradient(135deg, #3370FF, #5B8FF9);
    color: #fff;
    font-weight: 600;
    box-shadow: 0 4rpx 16rpx rgba(51, 112, 255, 0.3);
  }
}

.date-section {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 24rpx;
}

.date-picker {
  display: flex;
  align-items: center;
  gap: 12rpx;
  background: #fff;
  padding: 16rpx 28rpx;
  border-radius: 12rpx;
  font-size: 26rpx;
  color: #3370FF;
  font-weight: 500;
  box-shadow: 0 2rpx 12rpx rgba(0, 0, 0, 0.04);
}

.date-icon {
  font-size: 28rpx;
}

.date-range {
  font-size: 24rpx;
  color: #86909C;
}

.stats-row {
  display: flex;
  gap: 20rpx;
  margin-bottom: 24rpx;
}

.stat-item {
  flex: 1;
  background: #fff;
  border-radius: 20rpx;
  padding: 28rpx;
  text-align: center;
  box-shadow: 0 8rpx 32rpx rgba(0, 0, 0, 0.06);
}

.stat-value {
  font-size: 44rpx;
  font-weight: 750;
  color: #1D2129;
  &.success { color: #00B42A; }
  &.danger { color: #F53F3F; }
}

.stat-label {
  font-size: 24rpx;
  color: #86909C;
  margin-top: 8rpx;
}

.kanban-scroll {
  width: 100%;
}

.kanban-board {
  display: flex;
  gap: 24rpx;
  padding-bottom: 24rpx;
}

.kanban-column {
  width: 300rpx;
  background: #F7F8FA;
  border-radius: 20rpx;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  max-height: 900rpx;
}

.column-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 24rpx;
  border-bottom: 2rpx solid #E5E6EB;
}

.column-title {
  font-size: 28rpx;
  font-weight: 700;
  color: #1D2129;
}

.column-count {
  font-size: 24rpx;
  color: #86909C;
  background: #E5E6EB;
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  font-weight: 600;
}

.dot {
  width: 16rpx;
  height: 16rpx;
  border-radius: 50%;
  background: #86909C;
  margin-right: 12rpx;
}
.dot-not_started { background: #86909C; }
.dot-in_progress { background: #3370FF; }
.dot-overdue { background: #F53F3F; }
.dot-done { background: #00B42A; }
.dot-archived { background: #C9CDD4; }

.column-body {
  padding: 20rpx;
  display: flex;
  flex-direction: column;
  gap: 16rpx;
}

.task-card {
  background: #fff;
  border-radius: 16rpx;
  padding: 24rpx;
  box-shadow: 0 4rpx 16rpx rgba(0, 0, 0, 0.06);
  border: 1rpx solid rgba(229, 230, 235, 0.5);
}

.task-title {
  font-size: 28rpx;
  font-weight: 600;
  color: #1D2129;
  line-height: 1.4;
  margin-bottom: 16rpx;
}

.task-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16rpx;
}

.task-project {
  font-size: 24rpx;
  color: #86909C;
}

.task-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 24rpx;
  color: #86909C;
}

.task-assignee {
  display: flex;
  align-items: center;
  gap: 8rpx;
}

.assignee-icon {
  font-size: 24rpx;
}

.task-due.overdue {
  color: #F53F3F;
  font-weight: 600;
}

.column-empty {
  text-align: center;
  color: #C9CDD4;
  font-size: 24rpx;
  padding: 60rpx 0;
}
</style>
