<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h2>群聊</h2>
        <p>全员群与各项目群的实时沟通</p>
      </div>
      <el-button :loading="loading" @click="load">刷新会话</el-button>
    </div>

    <div class="chat-layout">
      <div class="card channel-pane" v-loading="loading">
        <div class="pane-title">会话</div>
        <div
          v-for="channel in channels"
          :key="channel.id"
          class="channel-item"
          :class="{ active: current?.id === channel.id }"
          @click="select(channel)"
        >
          <el-avatar :size="36" class="avatar" :class="channel.type === 'PROJECT' ? 'project' : ''">
            {{ (channel.name || '群').slice(0, 1) }}
          </el-avatar>
          <div class="channel-main">
            <div class="flex-between">
              <span class="channel-name ellipsis">{{ channel.name }}</span>
              <span class="tiny muted">{{ formatTime(channel.lastMessageAt) }}</span>
            </div>
            <div class="flex-between">
              <span class="channel-last ellipsis">{{ channel.lastMessage || '暂无消息' }}</span>
              <el-badge v-if="channel.unreadCount" :value="channel.unreadCount" :max="99" />
            </div>
          </div>
        </div>
        <el-empty v-if="!loading && !channels.length" description="暂无群聊" :image-size="70" />
      </div>

      <div class="chat-main">
        <ChatPanel
          v-if="current"
          :channel-id="current.id"
          :channel-name="current.name"
          @sent="markSent"
        />
        <div v-else class="card empty-chat">
          <el-empty description="选择一个会话开始沟通" />
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import dayjs from 'dayjs'
import { tenantApi } from '@/api'
import ChatPanel from '@/components/ChatPanel.vue'

const channels = ref<any[]>([])
const current = ref<any>(null)
const loading = ref(false)

const formatTime = (time: string) => {
  if (!time) return ''
  const d = dayjs(time)
  return d.isSame(dayjs(), 'day') ? d.format('HH:mm') : d.format('MM-DD')
}

const load = async () => {
  loading.value = true
  try {
    channels.value = await tenantApi.chatChannels()
    if (!current.value && channels.value.length) {
      current.value = channels.value[0]
    } else if (current.value) {
      const matched = channels.value.find((c: any) => c.id === current.value.id)
      if (matched) current.value = matched
    }
  } finally {
    loading.value = false
  }
}

const select = (channel: any) => {
  current.value = channel
  channel.unreadCount = 0
}

const markSent = () => {
  load()
}

onMounted(load)
</script>

<style scoped>
.chat-layout {
  display: grid;
  grid-template-columns: 300px 1fr;
  gap: 16px;
  align-items: start;
}
.channel-pane {
  padding: 16px;
  min-height: 560px;
}
.pane-title {
  font-size: 15px;
  font-weight: 650;
  margin-bottom: 12px;
}
.channel-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px;
  border-radius: 10px;
  cursor: pointer;
  margin-bottom: 4px;
}
.channel-item:hover {
  background: #f8fafc;
}
.channel-item.active {
  background: #edf3ff;
}
.channel-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}
.channel-name {
  font-size: 13.5px;
  font-weight: 600;
}
.channel-last {
  font-size: 12px;
  color: var(--app-muted);
  max-width: 180px;
}
.avatar {
  background: linear-gradient(135deg, #93c5fd, #3b82f6);
  font-weight: 700;
}
.avatar.project {
  background: linear-gradient(135deg, #a7f3d0, #10b981);
}
.empty-chat {
  min-height: 560px;
  display: flex;
  align-items: center;
  justify-content: center;
}
@media (max-width: 900px) {
  .chat-layout {
    grid-template-columns: 1fr;
  }
}
</style>
