<template>
  <view class="page-container">
    <!-- 状态筛选 -->
    <scroll-view scroll-x class="filter-scroll">
      <view class="filter-tabs">
        <view
          v-for="tab in statusTabs"
          :key="tab.value"
          class="filter-tab"
          :class="{ active: query.status === tab.value }"
          @click="changeStatus(tab.value)"
        >
          {{ tab.label }}
        </view>
      </view>
    </scroll-view>

    <!-- 任务列表 -->
    <view v-if="tasks.length" class="task-list">
      <view
        v-for="task in tasks"
        :key="task.id"
        class="task-card"
        @click="openTask(task)"
      >
        <view class="task-header">
          <view class="task-priority" :class="'priority-' + task.priority.toLowerCase()"></view>
          <view class="task-title">{{ task.title }}</view>
          <view class="tag" :class="'tag-' + taskStatusType(task.status)">{{ taskStatusLabel(task.status) }}</view>
        </view>
        <view v-if="task.description" class="task-desc">{{ task.description }}</view>
        <view class="task-footer">
          <view class="task-left">
            <view class="task-project">{{ task.projectName }}</view>
          </view>
          <view class="task-right">
            <view class="task-due" :class="{ overdue: isOverdue(task) }">
              <text class="due-icon">📅</text>
              <text>{{ formatDue(task.dueDate) }}</text>
            </view>
          </view>
        </view>
      </view>
    </view>
    <view v-else class="empty-state">
      <view class="empty-icon">📋</view>
      <view class="empty-text">暂无任务</view>
    </view>

    <!-- 加载更多 -->
    <view v-if="hasMore" class="load-more" @click="loadMore">加载更多</view>
  </view>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { onPullDownRefresh, onShow } from '@dcloudio/uni-app'
import { tenantApi } from '@/api'
import { taskStatusLabel, taskStatusType, isOverdue } from '@/utils/format'
import dayjs from 'dayjs'

const tasks = ref<any[]>([])
const total = ref(0)
const hasMore = ref(false)
const query = reactive<any>({ status: '', page: 1, size: 10 })

const statusTabs = [
  { label: '全部', value: '' },
  { label: '未开始', value: 'NOT_STARTED' },
  { label: '进行中', value: 'IN_PROGRESS' },
  { label: '逾期', value: 'OVERDUE' },
  { label: '结束', value: 'DONE' },
  { label: '归档', value: 'ARCHIVED' }
]

const openTask = (task: any) => uni.navigateTo({ url: `/pages/tasks/detail?id=${task.id}` })

const changeStatus = (status: string) => {
  query.status = status
  query.page = 1
  load()
}

const formatDue = (date: string) => {
  if (!date) return '无截止'
  const d = dayjs(date)
  if (d.isSame(dayjs(), 'day')) return '今天'
  if (d.isSame(dayjs().add(1, 'day'), 'day')) return '明天'
  return d.format('MM-DD')
}

const load = async () => {
  try {
    const params: any = { ...query }
    if (!params.status) delete params.status
    const data = await tenantApi.myTasks(params)
    tasks.value = data.list || []
    total.value = data.total || 0
    hasMore.value = tasks.value.length < total.value
  } catch (e) {
    console.error(e)
  }
}

const loadMore = async () => {
  query.page += 1
  try {
    const params: any = { ...query }
    if (!params.status) delete params.status
    const data = await tenantApi.myTasks(params)
    tasks.value = [...tasks.value, ...(data.list || [])]
    hasMore.value = tasks.value.length < total.value
  } catch (e) {
    query.page -= 1
    console.error(e)
  }
}

onShow(() => {
  query.page = 1
  load()
})

onPullDownRefresh(async () => {
  query.page = 1
  await load()
  uni.stopPullDownRefresh()
})
</script>

<style lang="scss" scoped>
.filter-scroll {
  margin-bottom: 24rpx;
}

.filter-tabs {
  display: flex;
  gap: 16rpx;
  padding: 8rpx 0;
}

.filter-tab {
  padding: 16rpx 32rpx;
  font-size: 26rpx;
  color: #4E5969;
  background: #fff;
  border-radius: 999rpx;
  white-space: nowrap;
  font-weight: 500;
  box-shadow: 0 2rpx 12rpx rgba(0, 0, 0, 0.04);
  &.active {
    background: linear-gradient(135deg, #3370FF, #5B8FF9);
    color: #fff;
    font-weight: 600;
    box-shadow: 0 8rpx 24rpx rgba(51, 112, 255, 0.3);
  }
}

.task-list {
  display: flex;
  flex-direction: column;
  gap: 20rpx;
}

.task-card {
  background: #fff;
  border-radius: 20rpx;
  padding: 28rpx;
  box-shadow: 0 8rpx 32rpx rgba(0, 0, 0, 0.06);
  border: 1rpx solid rgba(229, 230, 235, 0.5);
}

.task-header {
  display: flex;
  align-items: center;
  gap: 16rpx;
  margin-bottom: 16rpx;
}

.task-priority {
  width: 8rpx;
  height: 40rpx;
  border-radius: 999rpx;
  flex-shrink: 0;
  &.priority-high { background: #F53F3F; }
  &.priority-medium { background: #FF7D00; }
  &.priority-low { background: #86909C; }
}

.task-title {
  flex: 1;
  font-size: 30rpx;
  font-weight: 600;
  color: #1D2129;
  line-height: 1.4;
}

.task-desc {
  font-size: 26rpx;
  color: #4E5969;
  line-height: 1.6;
  margin-bottom: 20rpx;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.task-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.task-project {
  font-size: 24rpx;
  color: #86909C;
}

.task-due {
  display: flex;
  align-items: center;
  gap: 8rpx;
  font-size: 24rpx;
  color: #86909C;
  &.overdue {
    color: #F53F3F;
    font-weight: 600;
  }
}

.due-icon {
  font-size: 24rpx;
}

.empty-state {
  padding: 120rpx 0;
  text-align: center;
}

.empty-icon {
  font-size: 80rpx;
  margin-bottom: 20rpx;
  opacity: 0.3;
}

.empty-text {
  font-size: 26rpx;
  color: #86909C;
}

.load-more {
  text-align: center;
  padding: 32rpx;
  font-size: 26rpx;
  color: #3370FF;
  font-weight: 500;
}
</style>
