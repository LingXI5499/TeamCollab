<template>
  <view class="page-container">
    <view v-if="channels.length" class="channel-list">
      <view
        v-for="channel in channels"
        :key="channel.id"
        class="channel-item"
        @click="openChat(channel)"
      >
        <view class="channel-avatar" :class="{ project: channel.type === 'PROJECT' }">
          {{ (channel.name || '群').slice(0, 1) }}
        </view>
        <view class="channel-main">
          <view class="flex-between">
            <view class="channel-name">{{ channel.name }}</view>
            <view class="channel-time">{{ formatTime(channel.lastMessageAt) }}</view>
          </view>
          <view class="flex-between">
            <view class="channel-last">{{ channel.lastMessage || '暂无消息' }}</view>
            <view v-if="channel.unreadCount" class="unread-badge">{{ channel.unreadCount > 99 ? '99+' : channel.unreadCount }}</view>
          </view>
        </view>
      </view>
    </view>
    <view v-else class="empty-state">
      <view class="empty-icon">💬</view>
      <view class="empty-text">暂无群聊</view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { tenantApi } from '@/api'
import { formatTime } from '@/utils/format'

const channels = ref<any[]>([])

const openChat = (channel: any) => {
  uni.navigateTo({ url: `/pages/chat/detail?id=${channel.id}&name=${encodeURIComponent(channel.name)}` })
}

const load = async () => {
  try {
    channels.value = await tenantApi.chatChannels()
  } catch (e) {
    console.error(e)
  }
}

onShow(load)
</script>

<style lang="scss" scoped>
.channel-list {
  display: flex;
  flex-direction: column;
  gap: 8rpx;
}

.channel-item {
  display: flex;
  align-items: center;
  gap: 24rpx;
  padding: 28rpx;
  background: #fff;
  border-radius: 20rpx;
  box-shadow: 0 2rpx 12rpx rgba(0, 0, 0, 0.04);
}

.channel-avatar {
  width: 88rpx;
  height: 88rpx;
  border-radius: 24rpx;
  background: linear-gradient(135deg, #3370FF, #5B8FF9);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 36rpx;
  font-weight: 700;
  flex-shrink: 0;
  &.project {
    background: linear-gradient(135deg, #00B42A, #00D6B9);
  }
}

.channel-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 10rpx;
}

.channel-name {
  font-size: 30rpx;
  font-weight: 600;
  color: #1D2129;
}

.channel-time {
  font-size: 22rpx;
  color: #C9CDD4;
}

.channel-last {
  font-size: 26rpx;
  color: #86909C;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 400rpx;
}

.unread-badge {
  min-width: 40rpx;
  height: 40rpx;
  line-height: 40rpx;
  text-align: center;
  background: #F53F3F;
  color: #fff;
  border-radius: 999rpx;
  font-size: 22rpx;
  padding: 0 12rpx;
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
