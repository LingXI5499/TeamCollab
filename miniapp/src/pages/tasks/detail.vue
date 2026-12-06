<template>
  <view class="page-container" v-if="task">
    <!-- 任务信息 -->
    <view class="card">
      <view class="task-header">
        <view class="task-priority" :class="'priority-' + task.priority.toLowerCase()"></view>
        <view class="task-title">{{ task.title }}</view>
      </view>
      <view class="task-tags">
        <view class="tag" :class="'tag-' + taskStatusType(task.status)">{{ taskStatusLabel(task.status) }}</view>
        <view class="tag" :class="'tag-' + priorityType(task.priority)">{{ priorityLabel(task.priority) }}优先级</view>
        <view class="tag tag-info">{{ task.projectName }}</view>
      </view>
      <view class="detail-grid">
        <view class="detail-item">
          <view class="detail-label">负责人</view>
          <view class="detail-value">{{ task.assigneeName || '未指派' }}</view>
        </view>
        <view class="detail-item">
          <view class="detail-label">创建人</view>
          <view class="detail-value">{{ task.creatorName || '-' }}</view>
        </view>
        <view class="detail-item">
          <view class="detail-label">开始日期</view>
          <view class="detail-value">{{ task.startDate || '-' }}</view>
        </view>
        <view class="detail-item">
          <view class="detail-label">截止日期</view>
          <view class="detail-value" :class="{ danger: isOverdue(task) }">{{ task.dueDate || '-' }}</view>
        </view>
      </view>
      <view v-if="task.description" class="task-desc">
        <view class="desc-label">任务描述</view>
        <view class="desc-content">{{ task.description }}</view>
      </view>
    </view>

    <!-- 操作按钮 -->
    <view class="action-section">
      <button
        v-if="task.status === 'NOT_STARTED' || task.status === 'OVERDUE'"
        class="action-btn primary"
        @click="act('start')"
      >
        <text class="btn-icon">▶</text>
        <text>启动任务</text>
      </button>
      <button
        v-if="task.status === 'IN_PROGRESS' || task.status === 'OVERDUE'"
        class="action-btn success"
        @click="act('complete')"
      >
        <text class="btn-icon">✓</text>
        <text>完成任务</text>
      </button>
      <button
        v-if="task.status === 'DONE' || task.status === 'OVERDUE'"
        class="action-btn"
        @click="act('archive')"
      >
        <text class="btn-icon">📦</text>
        <text>归档</text>
      </button>
    </view>

    <!-- 评论 -->
    <view class="card">
      <view class="card-title">评论 <text class="count">{{ comments.length }}</text></view>
      <view v-if="comments.length" class="comment-list">
        <view v-for="item in comments" :key="item.id" class="comment-item">
          <view class="comment-avatar">{{ (item.userName || '?').slice(0, 1) }}</view>
          <view class="comment-main">
            <view class="comment-header">
              <view class="comment-user">{{ item.userName || '成员' }}</view>
              <view class="comment-time">{{ item.createdAt }}</view>
            </view>
            <view class="comment-content">{{ item.content }}</view>
          </view>
        </view>
      </view>
      <view v-else class="empty-state">暂无评论</view>
      <view class="comment-input">
        <input
          v-model="commentText"
          class="input-field"
          placeholder="输入评论内容..."
          placeholder-class="placeholder"
        />
        <button class="send-btn" :disabled="!commentText.trim()" @click="addComment">发送</button>
      </view>
    </view>

    <!-- 操作日志 -->
    <view class="card">
      <view class="card-title">操作日志</view>
      <view v-if="logs.length" class="log-list">
        <view v-for="log in logs" :key="log.id" class="log-item">
          <view class="log-dot" :class="'dot-' + log.action.toLowerCase()"></view>
          <view class="log-main">
            <view class="log-action">{{ actionLabel(log.action) }}</view>
            <view class="log-meta">
              {{ log.operatorName || '成员' }}
              <template v-if="log.fromStatus || log.toStatus">
                · {{ statusLabel(log.fromStatus) }} → {{ statusLabel(log.toStatus) }}
              </template>
            </view>
            <view v-if="log.remark" class="log-remark">{{ log.remark }}</view>
            <view class="log-time">{{ log.createdAt }}</view>
          </view>
        </view>
      </view>
      <view v-else class="empty-state">暂无日志</view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { tenantApi } from '@/api'
import { priorityLabel, priorityType, taskStatusLabel, taskStatusType, isOverdue } from '@/utils/format'

const task = ref<any>(null)
const comments = ref<any[]>([])
const logs = ref<any[]>([])
const commentText = ref('')
const taskId = ref(0)

const statusLabel = (s: string) => taskStatusLabel(s)
const actionLabel = (a: string) =>
  ({ CREATE: '创建任务', UPDATE: '更新任务', ASSIGN: '指派任务', START: '启动任务', COMPLETE: '完成任务', ARCHIVE: '归档任务' }[a] || a)

const load = async () => {
  try {
    task.value = await tenantApi.taskDetail(taskId.value)
    const [commentData, logData] = await Promise.all([
      tenantApi.comments(taskId.value),
      tenantApi.logs(taskId.value)
    ])
    comments.value = commentData
    logs.value = logData
  } catch (e) {
    console.error(e)
  }
}

const act = async (action: 'start' | 'complete' | 'archive') => {
  const api = action === 'start' ? tenantApi.startTask : action === 'complete' ? tenantApi.completeTask : tenantApi.archiveTask
  await api(taskId.value)
  uni.showToast({ title: '操作成功', icon: 'success' })
  await load()
}

const addComment = async () => {
  if (!commentText.value.trim()) return
  await tenantApi.addComment(taskId.value, { content: commentText.value.trim() })
  commentText.value = ''
  comments.value = await tenantApi.comments(taskId.value)
}

onLoad((options: any) => {
  taskId.value = Number(options.id)
  load()
})
</script>

<style lang="scss" scoped>
.task-header {
  display: flex;
  align-items: center;
  gap: 16rpx;
  margin-bottom: 20rpx;
}

.task-priority {
  width: 8rpx;
  height: 48rpx;
  border-radius: 999rpx;
  flex-shrink: 0;
  &.priority-high { background: #F53F3F; }
  &.priority-medium { background: #FF7D00; }
  &.priority-low { background: #86909C; }
}

.task-title {
  font-size: 36rpx;
  font-weight: 700;
  color: #1D2129;
  line-height: 1.4;
}

.task-tags {
  display: flex;
  gap: 12rpx;
  flex-wrap: wrap;
  margin-bottom: 28rpx;
}

.detail-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 20rpx;
  margin-bottom: 24rpx;
}

.detail-item {
  background: #F7F8FA;
  border-radius: 16rpx;
  padding: 20rpx;
}

.detail-label {
  font-size: 22rpx;
  color: #86909C;
  margin-bottom: 8rpx;
}

.detail-value {
  font-size: 28rpx;
  color: #1D2129;
  font-weight: 600;
  &.danger {
    color: #F53F3F;
  }
}

.task-desc {
  background: #F7F8FA;
  border-radius: 16rpx;
  padding: 24rpx;
}

.desc-label {
  font-size: 24rpx;
  color: #86909C;
  margin-bottom: 12rpx;
  font-weight: 500;
}

.desc-content {
  font-size: 28rpx;
  line-height: 1.7;
  color: #1D2129;
  white-space: pre-wrap;
}

.action-section {
  display: flex;
  gap: 20rpx;
  margin-bottom: 24rpx;
}

.action-btn {
  flex: 1;
  height: 88rpx;
  line-height: 88rpx;
  border-radius: 16rpx;
  font-size: 28rpx;
  font-weight: 600;
  background: #F2F3F5;
  color: #4E5969;
  border: none;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12rpx;
  &::after {
    border: none;
  }
  &.primary {
    background: linear-gradient(135deg, #3370FF, #5B8FF9);
    color: #fff;
    box-shadow: 0 8rpx 24rpx rgba(51, 112, 255, 0.3);
  }
  &.success {
    background: linear-gradient(135deg, #00B42A, #00D6B9);
    color: #fff;
    box-shadow: 0 8rpx 24rpx rgba(0, 180, 42, 0.3);
  }
}

.btn-icon {
  font-size: 32rpx;
}

.card-title {
  font-size: 30rpx;
  font-weight: 700;
  color: #1D2129;
  margin-bottom: 24rpx;
  display: flex;
  align-items: center;
  gap: 12rpx;
}

.count {
  font-size: 24rpx;
  color: #86909C;
  font-weight: 400;
}

.comment-list {
  display: flex;
  flex-direction: column;
  gap: 24rpx;
  margin-bottom: 24rpx;
}

.comment-item {
  display: flex;
  gap: 16rpx;
}

.comment-avatar {
  width: 64rpx;
  height: 64rpx;
  border-radius: 50%;
  background: linear-gradient(135deg, #3370FF, #5B8FF9);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 26rpx;
  font-weight: 600;
  flex-shrink: 0;
}

.comment-main {
  flex: 1;
  min-width: 0;
}

.comment-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10rpx;
}

.comment-user {
  font-size: 26rpx;
  font-weight: 600;
  color: #1D2129;
}

.comment-time {
  font-size: 22rpx;
  color: #C9CDD4;
}

.comment-content {
  font-size: 28rpx;
  line-height: 1.6;
  color: #4E5969;
  white-space: pre-wrap;
  background: #F7F8FA;
  padding: 20rpx;
  border-radius: 12rpx;
}

.comment-input {
  display: flex;
  gap: 16rpx;
  margin-top: 20rpx;
}

.input-field {
  flex: 1;
  height: 80rpx;
  background: #F7F8FA;
  border-radius: 12rpx;
  padding: 0 24rpx;
  font-size: 28rpx;
  color: #1D2129;
}

.placeholder {
  color: #C9CDD4;
}

.send-btn {
  width: 140rpx;
  height: 80rpx;
  line-height: 80rpx;
  background: linear-gradient(135deg, #3370FF, #5B8FF9);
  color: #fff;
  border-radius: 12rpx;
  font-size: 28rpx;
  font-weight: 600;
  border: none;
  &::after {
    border: none;
  }
  &[disabled] {
    background: #E5E6EB;
    color: #C9CDD4;
  }
}

.log-list {
  display: flex;
  flex-direction: column;
  gap: 28rpx;
}

.log-item {
  display: flex;
  gap: 20rpx;
}

.log-dot {
  width: 16rpx;
  height: 16rpx;
  border-radius: 50%;
  margin-top: 12rpx;
  flex-shrink: 0;
  &.dot-create { background: #3370FF; }
  &.dot-update { background: #FF7D00; }
  &.dot-start { background: #00B42A; }
  &.dot-complete { background: #00B42A; }
  &.dot-archive { background: #86909C; }
}

.log-main {
  flex: 1;
}

.log-action {
  font-size: 28rpx;
  font-weight: 600;
  color: #1D2129;
  margin-bottom: 8rpx;
}

.log-meta {
  font-size: 24rpx;
  color: #86909C;
  margin-bottom: 6rpx;
}

.log-remark {
  font-size: 24rpx;
  color: #4E5969;
  margin-bottom: 6rpx;
  background: #F7F8FA;
  padding: 12rpx;
  border-radius: 8rpx;
}

.log-time {
  font-size: 22rpx;
  color: #C9CDD4;
}
</style>
