<template>
  <view class="page-container">
    <!-- 项目选择 -->
    <view class="project-selector">
      <picker :range="projects" range-key="name" :value="projectIndex" @change="onProjectChange">
        <view class="picker-value">
          <text class="picker-icon">📁</text>
          <text class="picker-text">{{ currentProject?.name || '请选择项目' }}</text>
          <text class="picker-arrow">▼</text>
        </view>
      </picker>
    </view>

    <template v-if="currentProject">
      <!-- 目录 -->
      <scroll-view scroll-x class="folder-scroll">
        <view class="folder-tabs">
          <view
            class="folder-tab"
            :class="{ active: currentFolder === null }"
            @click="selectFolder(null)"
          >
            全部文件
          </view>
          <view
            v-for="folder in folders"
            :key="folder.id"
            class="folder-tab"
            :class="{ active: currentFolder === folder.id }"
            @click="selectFolder(folder.id)"
          >
            {{ folder.name }}
          </view>
        </view>
      </scroll-view>

      <!-- 文件列表 -->
      <view v-if="files.length" class="file-list">
        <view v-for="file in files" :key="file.id" class="file-item">
          <view class="file-icon">📄</view>
          <view class="file-info">
            <view class="file-name">{{ file.name }}</view>
            <view class="file-meta">{{ formatFileSize(file.size) }} · {{ file.uploaderName }} · {{ file.createdAt }}</view>
          </view>
          <view class="file-action" @click="download(file)">下载</view>
        </view>
      </view>
      <view v-else class="empty-state">
        <view class="empty-icon">📂</view>
        <view class="empty-text">当前目录还没有文件</view>
      </view>
    </template>
    <view v-else class="empty-state">
      <view class="empty-icon">📁</view>
      <view class="empty-text">请选择项目</view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { tenantApi, downloadFile } from '@/api'
import { formatFileSize } from '@/utils/format'

const projects = ref<any[]>([])
const currentProject = ref<any>(null)
const projectIndex = ref(0)
const folders = ref<any[]>([])
const files = ref<any[]>([])
const currentFolder = ref<number | null>(null)

const onProjectChange = async (e: any) => {
  projectIndex.value = Number(e.detail.value)
  currentProject.value = projects.value[projectIndex.value]
  currentFolder.value = null
  await Promise.all([loadFolders(), loadFiles()])
}

const selectFolder = (id: number | null) => {
  currentFolder.value = id
  loadFiles()
}

const loadProjects = async () => {
  try {
    projects.value = await tenantApi.projects({})
    if (projects.value.length && !currentProject.value) {
      currentProject.value = projects.value[0]
      await Promise.all([loadFolders(), loadFiles()])
    }
  } catch (e) {
    console.error(e)
  }
}

const loadFolders = async () => {
  if (!currentProject.value) return
  try {
    folders.value = await tenantApi.folders(currentProject.value.id)
  } catch (e) {
    console.error(e)
  }
}

const loadFiles = async () => {
  if (!currentProject.value) return
  try {
    files.value = await tenantApi.files(currentProject.value.id, currentFolder.value || undefined)
  } catch (e) {
    console.error(e)
  }
}

const download = async (file: any) => {
  try {
    uni.showLoading({ title: '下载中...' })
    const path = await downloadFile(file.id, file.name)
    uni.hideLoading()
    uni.openDocument({
      filePath: path,
      showMenu: true,
      fail: () => {
        uni.showToast({ title: '文件已下载', icon: 'success' })
      }
    })
  } catch (e) {
    uni.hideLoading()
    console.error(e)
  }
}

onLoad(async (options: any) => {
  await loadProjects()
  if (options.projectId) {
    const index = projects.value.findIndex((p: any) => p.id === Number(options.projectId))
    if (index >= 0) {
      projectIndex.value = index
      currentProject.value = projects.value[index]
      await Promise.all([loadFolders(), loadFiles()])
    }
  }
})
</script>

<style lang="scss" scoped>
.project-selector {
  margin-bottom: 24rpx;
}

.picker-value {
  background: #fff;
  border-radius: 20rpx;
  padding: 28rpx;
  display: flex;
  align-items: center;
  gap: 16rpx;
  box-shadow: 0 8rpx 32rpx rgba(0, 0, 0, 0.06);
}

.picker-icon {
  font-size: 36rpx;
}

.picker-text {
  flex: 1;
  font-size: 30rpx;
  font-weight: 600;
  color: #1D2129;
}

.picker-arrow {
  color: #86909C;
  font-size: 24rpx;
}

.folder-scroll {
  margin-bottom: 24rpx;
}

.folder-tabs {
  display: flex;
  gap: 16rpx;
  padding: 8rpx 0;
}

.folder-tab {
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

.file-list {
  display: flex;
  flex-direction: column;
  gap: 20rpx;
}

.file-item {
  display: flex;
  align-items: center;
  gap: 24rpx;
  background: #fff;
  border-radius: 20rpx;
  padding: 28rpx;
  box-shadow: 0 8rpx 32rpx rgba(0, 0, 0, 0.06);
}

.file-icon {
  font-size: 48rpx;
}

.file-info {
  flex: 1;
  min-width: 0;
}

.file-name {
  font-size: 30rpx;
  font-weight: 600;
  color: #1D2129;
  margin-bottom: 8rpx;
}

.file-meta {
  font-size: 24rpx;
  color: #86909C;
}

.file-action {
  font-size: 26rpx;
  color: #3370FF;
  padding: 16rpx 28rpx;
  background: #F0F5FF;
  border-radius: 12rpx;
  font-weight: 600;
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
