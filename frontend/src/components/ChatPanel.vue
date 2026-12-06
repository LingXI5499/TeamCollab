<template>
  <div class="chat-panel">
    <div class="chat-head">
      <div>
        <div class="chat-name">{{ channelName || '群聊' }}</div>
        <div class="tiny muted">项目群实时沟通</div>
      </div>
      <el-tag v-if="online" type="success" effect="plain" size="small" round>已连接</el-tag>
    </div>
    <div ref="scrollRef" v-loading="loading" class="chat-body">
      <div v-if="!messages.length" class="empty-state">还没有消息，发一条打个招呼吧</div>
      <div
        v-for="msg in messages"
        :key="msg.id"
        class="msg-row"
        :class="{ mine: msg.senderId === currentUserId }"
      >
        <el-avatar :size="32" class="avatar">{{ (msg.senderName || '?').slice(0, 1) }}</el-avatar>
        <div class="msg-main">
          <div class="msg-meta">
            <span>{{ msg.senderName || '成员' }}</span>
            <span class="tiny muted">{{ formatTime(msg.createdAt) }}</span>
          </div>
          <div class="msg-bubble">
            {{ msg.content }}
            <div v-if="msg.fileUrl" class="file-line">
              <el-icon><Document /></el-icon>
              <a :href="msg.fileUrl" target="_blank">查看附件</a>
            </div>
          </div>
        </div>
      </div>
    </div>
    <div class="chat-input">
      <el-input
        v-model="content"
        type="textarea"
        :rows="3"
        resize="none"
        placeholder="输入消息，Enter 发送，Shift + Enter 换行"
        @keydown.enter.exact.prevent="send"
      />
      <div class="flex-between">
        <span class="tiny muted">消息会实时推送给项目群成员</span>
        <el-button type="primary" :disabled="!content.trim()" @click="send">发送</el-button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import dayjs from 'dayjs'
import { tenantApi } from '@/api'

const props = defineProps<{ channelId?: number; channelName?: string }>()
const emit = defineEmits<{ (e: 'sent'): void }>()

const messages = ref<any[]>([])
const content = ref('')
const loading = ref(false)
const online = ref(false)
const scrollRef = ref<HTMLElement>()
const currentUserId = JSON.parse(localStorage.getItem('teamtask_user') || '{}')?.userId
let socket: WebSocket | null = null

const formatTime = (time: string) => (time ? dayjs(time).format('MM-DD HH:mm') : '')

const scrollBottom = async () => {
  await nextTick()
  if (scrollRef.value) {
    scrollRef.value.scrollTop = scrollRef.value.scrollHeight
  }
}

const appendMessage = (msg: any) => {
  if (!msg || !msg.id) return
  if (messages.value.some((m) => m.id === msg.id)) return
  messages.value.push(msg)
  scrollBottom()
}

const load = async () => {
  if (!props.channelId) return
  loading.value = true
  try {
    messages.value = await tenantApi.chatMessages(props.channelId, 80)
    await tenantApi.markRead(props.channelId)
    scrollBottom()
  } finally {
    loading.value = false
  }
}

const subscribe = () => {
  if (socket?.readyState === WebSocket.OPEN && props.channelId) {
    socket.send(JSON.stringify({ type: 'SUBSCRIBE', channelId: props.channelId }))
  }
}

const connect = () => {
  const token = localStorage.getItem('teamtask_token')
  if (!token) return
  const protocol = window.location.protocol === 'https:' ? 'wss' : 'ws'
  socket = new WebSocket(`${protocol}://${window.location.host}/ws/chat?token=${token}`)
  socket.onopen = () => {
    online.value = true
    subscribe()
  }
  socket.onclose = () => {
    online.value = false
  }
  socket.onmessage = (event) => {
    try {
      const payload = JSON.parse(event.data)
      if (payload.type === 'MESSAGE' && payload.data?.channelId === props.channelId) {
        appendMessage(payload.data)
      }
    } catch {
      // ignore
    }
  }
}

const send = async () => {
  if (!props.channelId || !content.value.trim()) return
  const text = content.value.trim()
  content.value = ''
  const message = await tenantApi.sendMessage(props.channelId, { content: text, msgType: 'TEXT' })
  appendMessage(message)
  emit('sent')
}

watch(() => props.channelId, async (id) => {
  if (!id) return
  await load()
  subscribe()
})

onMounted(async () => {
  connect()
  await load()
})

onBeforeUnmount(() => {
  socket?.close()
  socket = null
})
</script>

<style scoped>
.chat-panel {
  display: flex;
  flex-direction: column;
  height: 560px;
  background: #fff;
  border: 1px solid var(--app-border);
  border-radius: 14px;
  overflow: hidden;
}
.chat-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 18px;
  border-bottom: 1px solid var(--app-border);
}
.chat-name {
  font-weight: 650;
}
.chat-body {
  flex: 1;
  overflow-y: auto;
  padding: 16px 18px;
  background: #fafbfe;
}
.msg-row {
  display: flex;
  gap: 10px;
  margin-bottom: 16px;
}
.msg-row.mine {
  flex-direction: row-reverse;
}
.msg-row.mine .msg-main {
  align-items: flex-end;
}
.msg-main {
  display: flex;
  flex-direction: column;
  max-width: 72%;
}
.msg-meta {
  display: flex;
  gap: 8px;
  font-size: 12px;
  color: var(--app-muted);
  margin-bottom: 4px;
}
.msg-bubble {
  background: #fff;
  border: 1px solid #e8edf5;
  padding: 10px 12px;
  border-radius: 10px;
  font-size: 13.5px;
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-word;
}
.msg-row.mine .msg-bubble {
  background: #2563eb;
  border-color: #2563eb;
  color: #fff;
}
.file-line {
  margin-top: 6px;
  display: flex;
  align-items: center;
  gap: 4px;
}
.file-line a {
  text-decoration: underline;
}
.chat-input {
  padding: 12px 18px 16px;
  border-top: 1px solid var(--app-border);
  display: flex;
  flex-direction: column;
  gap: 8px;
}
</style>
