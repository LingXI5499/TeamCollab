<template>
  <view class="page-container">
    <view v-if="projects.length" class="project-list">
      <view
        v-for="project in projects"
        :key="project.id"
        class="project-card"
        @click="openProject(project)"
      >
        <view class="project-header">
          <view class="project-name">{{ project.name }}</view>
          <view class="tag" :class="'tag-' + projectStatusType(project.status)">{{ projectStatusLabel(project.status) }}</view>
        </view>
        <view class="project-code">{{ project.code }}</view>
        <view v-if="project.description" class="project-desc">{{ project.description }}</view>
        <view class="project-progress">
          <view class="flex-between">
            <view class="progress-label">任务进度</view>
            <view class="progress-value">{{ project.taskDone || 0 }} / {{ project.taskTotal || 0 }}</view>
          </view>
          <view class="progress-bar">
            <view class="progress-fill" :style="{ width: progress(project) + '%' }"></view>
          </view>
        </view>
        <view class="project-footer">
          <view class="footer-item">
            <text class="footer-icon">👤</text>
            <text>{{ project.ownerName || '未指定' }}</text>
          </view>
          <view class="footer-item">
            <text class="footer-icon">👥</text>
            <text>{{ project.memberCount || 0 }} 人</text>
          </view>
          <view class="footer-item">
            <text class="footer-icon">📅</text>
            <text>{{ project.endDate || '未设置' }}</text>
          </view>
        </view>
      </view>
    </view>
    <view v-else class="empty-state">
      <view class="empty-icon">📁</view>
      <view class="empty-text">暂无项目</view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onPullDownRefresh, onShow } from '@dcloudio/uni-app'
import { tenantApi } from '@/api'
import { projectStatusLabel, projectStatusType } from '@/utils/format'

const projects = ref<any[]>([])

const progress = (project: any) => {
  const total = Number(project.taskTotal || 0)
  if (!total) return 0
  return Math.round((Number(project.taskDone || 0) * 100) / total)
}

const openProject = (project: any) => uni.navigateTo({ url: `/pages/projects/detail?id=${project.id}` })

const load = async () => {
  try {
    projects.value = await tenantApi.projects({})
  } catch (e) {
    console.error(e)
  }
}

onShow(load)

onPullDownRefresh(async () => {
  await load()
  uni.stopPullDownRefresh()
})
</script>

<style lang="scss" scoped>
.project-list {
  display: flex;
  flex-direction: column;
  gap: 24rpx;
}

.project-card {
  background: #fff;
  border-radius: 24rpx;
  padding: 32rpx;
  box-shadow: 0 8rpx 32rpx rgba(0, 0, 0, 0.06);
  border: 1rpx solid rgba(229, 230, 235, 0.5);
}

.project-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20rpx;
  margin-bottom: 12rpx;
}

.project-name {
  font-size: 34rpx;
  font-weight: 700;
  color: #1D2129;
}

.project-code {
  font-size: 24rpx;
  color: #86909C;
  margin-bottom: 16rpx;
}

.project-desc {
  font-size: 26rpx;
  color: #4E5969;
  line-height: 1.6;
  margin-bottom: 24rpx;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.project-progress {
  margin-bottom: 24rpx;
}

.progress-label {
  font-size: 24rpx;
  color: #86909C;
}

.progress-value {
  font-size: 26rpx;
  color: #3370FF;
  font-weight: 600;
}

.progress-bar {
  height: 12rpx;
  border-radius: 999rpx;
  background: #E5E6EB;
  overflow: hidden;
  margin-top: 12rpx;
}

.progress-fill {
  height: 100%;
  border-radius: 999rpx;
  background: linear-gradient(90deg, #3370FF, #5B8FF9);
}

.project-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-top: 20rpx;
  border-top: 1rpx solid #F2F3F5;
}

.footer-item {
  display: flex;
  align-items: center;
  gap: 8rpx;
  font-size: 24rpx;
  color: #86909C;
}

.footer-icon {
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
</style>
