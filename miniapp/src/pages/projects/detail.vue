<template>
  <view class="page-container" v-if="project">
    <!-- 项目信息 -->
    <view class="card">
      <view class="project-name">{{ project.name }}</view>
      <view class="project-tags">
        <view class="tag" :class="'tag-' + projectStatusType(project.status)">{{ projectStatusLabel(project.status) }}</view>
        <view class="tag tag-info">{{ project.code }}</view>
      </view>
      <view v-if="project.description" class="project-desc">{{ project.description }}</view>
      <view class="detail-grid">
        <view class="detail-item">
          <view class="detail-label">负责人</view>
          <view class="detail-value">{{ project.ownerName || '-' }}</view>
        </view>
        <view class="detail-item">
          <view class="detail-label">项目类型</view>
          <view class="detail-value">{{ project.projectType || '-' }}</view>
        </view>
        <view class="detail-item">
          <view class="detail-label">开始日期</view>
          <view class="detail-value">{{ project.startDate || '-' }}</view>
        </view>
        <view class="detail-item">
          <view class="detail-label">结束日期</view>
          <view class="detail-value">{{ project.endDate || '-' }}</view>
        </view>
      </view>
    </view>

    <!-- 统计 -->
    <view class="stats-grid">
      <view class="stat-item">
        <view class="stat-icon primary">📋</view>
        <view class="stat-value">{{ project.taskTotal || 0 }}</view>
        <view class="stat-label">任务总数</view>
      </view>
      <view class="stat-item">
        <view class="stat-icon success">✓</view>
        <view class="stat-value success">{{ project.taskDone || 0 }}</view>
        <view class="stat-label">已完成</view>
      </view>
      <view class="stat-item">
        <view class="stat-icon warning">👥</view>
        <view class="stat-value">{{ project.memberCount || 0 }}</view>
        <view class="stat-label">项目成员</view>
      </view>
    </view>

    <!-- 快捷操作 -->
    <view class="quick-section">
      <view class="section-title">快捷操作</view>
      <view class="quick-grid">
        <view class="quick-item" @click="navToChat">
          <view class="quick-icon" style="background: linear-gradient(135deg, #3370FF, #5B8FF9)">
            <text class="icon">💬</text>
          </view>
          <view class="quick-label">项目群聊</view>
        </view>
        <view class="quick-item" @click="navToFiles">
          <view class="quick-icon" style="background: linear-gradient(135deg, #722ED1, #B37FEB)">
            <text class="icon">📂</text>
          </view>
          <view class="quick-label">资料库</view>
        </view>
        <view class="quick-item" @click="navToTasks">
          <view class="quick-icon" style="background: linear-gradient(135deg, #00B42A, #00D6B9)">
            <text class="icon">📋</text>
          </view>
          <view class="quick-label">项目任务</view>
        </view>
      </view>
    </view>

    <!-- 项目成员 -->
    <view class="card">
      <view class="card-title">项目成员 <text class="count">{{ members.length }}</text></view>
      <view v-if="members.length" class="member-list">
        <view v-for="member in members" :key="member.id" class="member-item">
          <view class="member-avatar">{{ (member.userName || '?').slice(0, 1) }}</view>
          <view class="member-info">
            <view class="member-name">{{ member.userName }}</view>
            <view class="member-meta">{{ member.departmentName || '未分配部门' }} · {{ roleLabel(member.projectRole) }}</view>
          </view>
        </view>
      </view>
      <view v-else class="empty-state">暂无成员</view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { tenantApi } from '@/api'
import { projectStatusLabel, projectStatusType } from '@/utils/format'

const project = ref<any>(null)
const members = ref<any[]>([])
const projectId = ref(0)

const roleLabel = (role: string) =>
  ({ PM: '项目经理', PO: '产品经理', DEV: '开发', QA: '测试', IMP: '实施' }[role] || role || '-')

const navToChat = () => {
  if (project.value?.chatChannelId) {
    uni.navigateTo({ url: `/pages/chat/detail?id=${project.value.chatChannelId}&name=${encodeURIComponent(project.value.name + '项目群')}` })
  } else {
    uni.showToast({ title: '暂无项目群', icon: 'none' })
  }
}

const navToFiles = () => {
  uni.navigateTo({ url: `/pages/files/index?projectId=${projectId.value}` })
}

const navToTasks = () => {
  uni.navigateTo({ url: `/pages/tasks/index?projectId=${projectId.value}` })
}

const load = async () => {
  try {
    const data = await tenantApi.projectDetail(projectId.value)
    project.value = data.project
    members.value = data.members || []
  } catch (e) {
    console.error(e)
  }
}

onLoad((options: any) => {
  projectId.value = Number(options.id)
  load()
})
</script>

<style lang="scss" scoped>
.project-name {
  font-size: 40rpx;
  font-weight: 700;
  color: #1D2129;
  margin-bottom: 16rpx;
}

.project-tags {
  display: flex;
  gap: 12rpx;
  margin-bottom: 20rpx;
}

.project-desc {
  font-size: 28rpx;
  color: #4E5969;
  line-height: 1.6;
  margin-bottom: 24rpx;
}

.detail-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 20rpx;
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
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 20rpx;
  margin-bottom: 24rpx;
}

.stat-item {
  background: #fff;
  border-radius: 20rpx;
  padding: 32rpx 20rpx;
  text-align: center;
  box-shadow: 0 8rpx 32rpx rgba(0, 0, 0, 0.06);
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
}

.stat-value {
  font-size: 40rpx;
  font-weight: 750;
  color: #1D2129;
  &.success { color: #00B42A; }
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
  grid-template-columns: repeat(3, 1fr);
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

.member-list {
  display: flex;
  flex-direction: column;
  gap: 20rpx;
}

.member-item {
  display: flex;
  align-items: center;
  gap: 20rpx;
  padding: 20rpx;
  background: #F7F8FA;
  border-radius: 16rpx;
}

.member-avatar {
  width: 72rpx;
  height: 72rpx;
  border-radius: 50%;
  background: linear-gradient(135deg, #3370FF, #5B8FF9);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 28rpx;
  font-weight: 600;
}

.member-info {
  flex: 1;
}

.member-name {
  font-size: 28rpx;
  font-weight: 600;
  color: #1D2129;
}

.member-meta {
  font-size: 24rpx;
  color: #86909C;
  margin-top: 4rpx;
}
</style>
