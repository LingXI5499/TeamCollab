<template>
  <view class="chat-page">
    <!-- 消息列表 -->
    <scroll-view
      class="message-list"
      scroll-y
      :scroll-top="scrollTop"
      :scroll-with-animation="true"
    >
      <view v-if="!messages.length" class="empty-state">
        <view class="empty-icon">💬</view>
        <view class="empty-text">还没有消息，发一条打个招呼吧</view>
      </view>
      <view
        v-for="msg in messages"
        :key="msg.id"
        class="msg-row"
        :class="{ mine: msg.senderId === currentUserId }"
      >
        <view class="msg-avatar">{{ (msg.senderName || '?').slice(0, 1) }}</view>
        <view class="msg-main">
          <view class="msg-meta">
            <text class="msg-sender">{{ msg.senderName || '成员' }}</text>
            <text class="msg-time">{{ formatTime(msg.createdAt) }}</text>
          </view>
          <view class="msg-bubble">{{ msg.content }}</view>
        </view>
      </view>
    </scroll-view>

    <!-- 输入框 -->
    <view class="input-bar">
      <input
        v-model="content"
        class="msg-input"
        placeholder="输入消息..."
        placeholder-class="placeholder"
        @confirm="send"
      />
      <button class="send-btn" :disabled="!content.trim()" @click="send">
        <text class="send-icon">➤</text>
      </button>
    </view>
  </view>
</template>

<script setup lang="ts">
import { nextTick, ref } from 'vue'
import { onLoad, onUnload } from '@dcloudio/uni-app'
import { tenantApi, connectWebSocket } from '@/api'
import { useAuthStore } from '@/stores/auth'
import { formatTime } from '@/utils/format'

const auth = useAuthStore()
const messages = ref<any[]>([])
const content = ref('')
const channelId = ref(0)
const channelName = ref('')
const currentUserId = ref(auth.userId)
const scrollTop = ref(0)
let socket: any = null

const load = async () => {
  try {
    messages.value = await tenantApi.chatMessages(channelId.value, 80)
    await tenantApi.markRead(channelId.value)
    scrollBottom()
  } catch (e) {
    console.error(e)
  }
}

const scrollBottom = async () => {
  await nextTick()
  scrollTop.value = 999999
}

const appendMessage = (msg: any) => {
  if (!msg || !msg.id) return
  if (messages.value.some((m) => m.id === msg.id)) return
  messages.value.push(msg)
  scrollBottom()
}

const connect = () => {
  socket = connectWebSocket((payload: any) => {
    if (payload.type === 'MESSAGE' && payload.data?.channelId === channelId.value) {
      appendMessage(payload.data)
    }
  })
  if (socket) {
    socket.onOpen(() => {
      socket.send({
        data: JSON.stringify({ type: 'SUBSCRIBE', channelId: channelId.value })
      })
    })
  }
}

const send = async () => {
  if (!content.value.trim()) return
  const text = content.value.trim()
  content.value = ''
  try {
    const message = await tenantApi.sendMessage(channelId.value, { content: text, msgType: 'TEXT' })
    appendMessage(message)
  } catch (e) {
    console.error(e)
  }
}

onLoad((options: any) => {
  channelId.value = Number(options.id)
  channelName.value = decodeURIComponent(options.name || '')
  uni.setNavigationBarTitle({ title: channelName.value })
  load()
  connect()
})

onUnload(() => {
  if (socket) {
    socket.close()
    socket = null
  }
})
</script>

<style lang="scss" scoped>
.chat-page {
  display: flex;
  flex-direction: column;
  height: 100vh;
  background: #F5F6F7;
}

.message-list {
  flex: 1;
  padding: 24rpx;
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

.msg-row {
  display: flex;
  gap: 20rpx;
  margin-bottom: 28rpx;
  &.mine {
    flex-direction: row-reverse;
    .msg-main {
      align-items: flex-end;
    }
    .msg-bubble {
      background: linear-gradient(135deg, #3370FF, #5B8FF9);
      color: #fff;
    }
    .msg-avatar {
      background: linear-gradient(135deg, #00B42A, #00D6B9);
    }
  }
}

.msg-avatar {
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
  flex-shrink: 0;
}

.msg-main {
  display: flex;
  flex-direction: column;
  max-width: 70%;
}

.msg-meta {
  display: flex;
  gap: 16rpx;
  margin-bottom: 10rpx;
}

.msg-sender {
  font-size: 24rpx;
  color: #4E5969;
  font-weight: 500;
}

.msg-time {
  font-size: 22rpx;
  color: #C9CDD4;
}

.msg-bubble {
  background: #fff;
  padding: 24rpx 28rpx;
  border-radius: 20rpx;
  font-size: 28rpx;
  line-height: 1.6;
  word-break: break-word;
  white-space: pre-wrap;
  box-shadow: 0 4rpx 16rpx rgba(0, 0, 0, 0.06);
}

.input-bar {
  display: flex;
  gap: 20rpx;
  padding: 24rpx;
  background: #fff;
  border-top: 1rpx solid #E5E6EB;
  padding-bottom: calc(24rpx + env(safe-area-inset-bottom));
}

.msg-input {
  flex: 1;
  height: 80rpx;
  background: #F7F8FA;
  border-radius: 16rpx;
  padding: 0 28rpx;
  font-size: 28rpx;
  color: #1D2129;
}

.placeholder {
  color: #C9CDD4;
}

.send-btn {
  width: 80rpx;
  height: 80rpx;
  line-height: 80rpx;
  background: linear-gradient(135deg, #3370FF, #5B8FF9);
  color: #fff;
  border-radius: 50%;
  font-size: 32rpx;
  border: none;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 8rpx 24rpx rgba(51, 112, 255, 0.3);
  &::after {
    border: none;
  }
  &[disabled] {
    background: #E5E6EB;
    color: #C9CDD4;
    box-shadow: none;
  }
}

.send-icon {
  font-size: 32rpx;
}
</style>
