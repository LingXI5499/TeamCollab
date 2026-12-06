<template>
  <view class="page-container">
    <view class="flex-between mb-20">
      <view class="card-title">站内通知</view>
      <view class="read-all" @click="readAll">全部已读</view>
    </view>

    <view v-if="notifications.length" class="notification-list">
      <view
        v-for="item in notifications"
        :key="item.id"
        class="notification-item"
        :class="{ unread: !item.isRead }"
        @click="readOne(item)"
      >
        <view class="notification-header">
          <view class="notification-title">{{ item.title }}</view>
          <view v-if="!item.isRead" class="unread-dot"></view>
        </view>
        <view class="notification-content">{{ item.content }}</view>
        <view class="notification-time">{{ item.createdAt }}</view>
      </view>
    </view>
    <view v-else class="empty-state">
      <view class="empty-icon">🔔</view>
      <view class="empty-text">暂无通知</view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { tenantApi } from '@/api'

const notifications = ref<any[]>([])

const load = async () => {
  try {
    notifications.value = await tenantApi.notifications()
  } catch (e) {
    console.error(e)
  }
}

const readOne = async (item: any) => {
  if (!item.isRead) {
    await tenantApi.readNotification(item.id)
    item.isRead = true
  }
  if (item.bizType === 'TASK' && item.bizId) {
    uni.navigateTo({ url: `/pages/tasks/detail?id=${item.bizId}` })
  }
}

const readAll = async () => {
  await tenantApi.readAllNotifications()
  uni.showToast({ title: '已全部标记为已读', icon: 'success' })
  await load()
}

onShow(load)
</script>

<style lang="scss" scoped>
.card-title {
  font-size: 32rpx;
  font-weight: 700;
  color: #1D2129;
}

.read-all {
  font-size: 26rpx;
  color: #3370FF;
  font-weight: 500;
}

.notification-list {
  display: flex;
  flex-direction: column;
  gap: 20rpx;
}

.notification-item {
  background: #fff;
  border-radius: 20rpx;
  padding: 28rpx;
  box-shadow: 0 8rpx 32rpx rgba(0, 0, 0, 0.06);
  &.unread {
    border-left: 6rpx solid #3370FF;
  }
}

.notification-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12rpx;
}

.notification-title {
  font-size: 30rpx;
  font-weight: 600;
  color: #1D2129;
}

.unread-dot {
  width: 16rpx;
  height: 16rpx;
  border-radius: 50%;
  background: #F53F3F;
}

.notification-content {
  font-size: 28rpx;
  color: #4E5969;
  line-height: 1.6;
  margin-bottom: 12rpx;
}

.notification-time {
  font-size: 24rpx;
  color: #C9CDD4;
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
