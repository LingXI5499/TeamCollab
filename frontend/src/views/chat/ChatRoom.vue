<template>
  <div class="chat-page">
    <!-- 页头：与原型一致，先说明这一页是什么 -->
    <div class="page-head">
      <div>
        <h1>团队群聊</h1>
        <p>消息落库可追溯，实时靠推送；断线重连会自动补齐，发送失败可重试。</p>
      </div>
      <div class="page-actions">
        <el-select
          v-if="projects.length"
          v-model="projectId"
          class="project-select"
          placeholder="选择项目群"
        >
          <el-option
            v-for="project in projects"
            :key="project.projectId"
            :label="project.projectName"
            :value="project.projectId"
          />
        </el-select>
        <el-tag :type="socket.connected.value ? 'success' : 'info'" size="small">
          {{ socket.connected.value ? '实时连接正常' : '实时连接已断开，正在重连' }}
        </el-tag>
      </div>
    </div>

    <!-- 没有项目身份时的兜底：群成员 = 项目成员，先加入项目才能进群 -->
    <el-card v-if="projectLoading" shadow="never" class="empty-card">
      <el-skeleton :rows="3" animated />
    </el-card>
    <el-card v-else-if="projects.length === 0" shadow="never" class="empty-card">
      <el-empty description="你还没有加入任何项目">
        <p class="empty-hint">项目群成员与项目成员一致。先让项目负责人把你加入项目，再回来群聊。</p>
        <el-button type="primary" @click="$router.push('/projects')">去看项目</el-button>
      </el-empty>
    </el-card>

    <div v-else class="chat-shell">
      <!-- 会话列表 -->
      <aside class="chat-side">
        <div class="side-head">
          <div class="side-title"><b>消息</b><span>{{ channels.length }} 个会话</span></div>
          <el-input v-model="keyword" placeholder="搜索会话…" size="small" clearable />
        </div>
        <div class="conv-list">
          <div
            v-for="channel in filteredChannels"
            :key="channel.id"
            class="conv"
            :class="{ active: channel.id === activeChannelId }"
            @click="selectChannel(channel)"
          >
            <span class="conv-av">{{ channel.channelName.slice(0, 1) }}</span>
            <div class="conv-body">
              <div class="conv-top">
                <b>{{ channel.channelName }}</b>
                <span class="conv-type">{{ channel.channelType === 'PROJECT' ? '项目群' : '话题群' }}</span>
              </div>
              <div class="conv-msg">{{ lastMessageOf(channel.id) }}</div>
            </div>
            <span v-if="channel.unread > 0" class="conv-badge">{{ channel.unread > 99 ? '99+' : channel.unread }}</span>
          </div>
          <el-empty v-if="!loading && filteredChannels.length === 0" description="还没有会话" :image-size="60" />
        </div>
      </aside>

      <!-- 聊天主区 -->
      <section class="chat-main">
        <header class="main-head">
          <span class="head-av">{{ activeChannel?.channelName.slice(0, 1) || '群' }}</span>
          <div class="head-info">
            <b>{{ activeChannel?.channelName || '选择会话' }}</b>
            <span>{{ channelHint }}</span>
          </div>
        </header>

        <div ref="streamRef" class="stream" @scroll="onScroll">
          <div v-if="hasMore" class="load-more">
            <el-button link :loading="loadingMore" @click="loadMore">加载更早的消息</el-button>
          </div>

          <template v-for="(msg, index) in messages" :key="msg.id">
            <div v-if="showDaySeparator(index)" class="day-sep">
              <span>{{ dayLabel(msg.createTime) }}</span>
            </div>

            <div v-if="msg.msgType === 'SYSTEM'" class="sys-msg">
              <span>{{ msg.content }}</span>
            </div>

            <div v-else-if="msg.isDeleted === 1" class="sys-msg">
              <span>{{ senderLabel(msg) }} 撤回了一条消息</span>
            </div>

            <div v-else class="msg" :class="{ mine: isMine(msg) }">
              <span class="msg-av" :style="{ background: avatarColor(msg.senderId) }">
                {{ senderLabel(msg).slice(0, 1) }}
              </span>
              <div class="msg-body">
                <div class="msg-name">{{ senderLabel(msg) }}</div>
                <div class="msg-bubble">{{ msg.content }}</div>
                <div class="msg-time">{{ timeOf(msg.createTime) }}</div>
              </div>
            </div>
          </template>

          <el-empty v-if="!loading && messages.length === 0" description="还没有消息，说点什么吧" :image-size="70" />
        </div>

        <div class="compose">
          <el-input
            v-model="draft"
            type="textarea"
            :rows="3"
            maxlength="5000"
            resize="none"
            :placeholder="`发消息到「${activeChannel?.channelName || ''}」…（Enter 发送，Shift + Enter 换行）`"
            @keydown.enter="onEnter"
          />
          <div class="compose-foot">
            <span class="compose-hint">群消息对所有成员可见；敏感信息请走私聊。</span>
            <el-button type="primary" :loading="sending" @click="send">发送</el-button>
          </div>
        </div>
      </section>

      <!-- 会话信息：群成员 = 项目成员 -->
      <aside class="chat-right">
        <div class="right-head">
          <b>会话信息</b>
          <span>{{ projectMembers.length }} 位项目成员</span>
        </div>
        <el-descriptions v-if="activeChannel" :column="1" border size="small" class="right-desc">
          <el-descriptions-item label="名称">{{ activeChannel.channelName }}</el-descriptions-item>
          <el-descriptions-item label="类型">
            {{ activeChannel.channelType === 'PROJECT' ? '项目群' : '话题群' }}
          </el-descriptions-item>
          <el-descriptions-item label="编码">{{ activeChannel.channelCode }}</el-descriptions-item>
        </el-descriptions>

        <div class="member-list">
          <div v-for="member in projectMembers" :key="member.memberId" class="member-row">
            <span class="member-av" :style="{ background: avatarColor(member.memberId) }">
              {{ (member.userName || '?').slice(0, 1) }}
            </span>
            <div class="member-info">
              <b>{{ member.userName }}</b>
              <span>{{ (member.roleNames || []).join(' / ') || '项目成员' }}</span>
            </div>
          </div>
          <el-empty v-if="projectMembers.length === 0" description="暂无项目成员" :image-size="50" />
        </div>
        <el-alert
          type="info"
          :closable="false"
          class="right-tip"
          title="群成员随项目成员变化"
          description="移出项目后立即失去群访问权限；观察员在项目内只读，不能发言。"
        />
      </aside>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { meApi, projectApi, type ProjectMemberItem } from '@/api'
import { chatApi, type ChatChannelVO, type ChatMessageVO } from '@/api/chat'
import { HttpError } from '@/api/http'
import { useChatSocket, type ChatPushFrame } from '@/composables/useChatSocket'

/**
 * 团队群聊：三栏布局（会话 / 消息 / 会话信息），对齐 prototype/team-admin.html#chat。
 *
 * 数据来源分工：
 *   历史消息 → REST（游标分页，进页面只拉最新一页）
 *   新消息   → WebSocket 推送（MESSAGE / RECALL）
 *   发送     → REST（落库成功即返回，WS 会把同一条再推回来，靠 messageId 去重）
 */
const route = useRoute()
const router = useRouter()

const projectId = ref<string>((route.query.projectId as string) || localStorage.getItem('tc.lastProjectId') || '')
const projects = ref<Array<{ projectId: string; projectName: string; roles: string[] }>>([])
const projectMembers = ref<ProjectMemberItem[]>([])
const projectLoading = ref(true)
const memberMap = ref<Record<string, string>>({})
let loadedProjectId = ''

const loading = ref(false)
const loadingMore = ref(false)
const sending = ref(false)
const channels = ref<ChatChannelVO[]>([])
const activeChannelId = ref('')
const messages = ref<ChatMessageVO[]>([])
const hasMore = ref(false)
const keyword = ref('')
const draft = ref('')
const streamRef = ref<HTMLElement>()
const lastMessageMap = ref<Record<string, string>>({})

// 自己发的消息：后端只给 senderId（tenant_member），前端没有成员表，
// 所以用"本次会话发出的 messageId / clientMsgId"来判定"我的消息"，避免误判他人
const myMessageIds = new Set<string>()
const myClientIds = new Set<string>()

const activeChannel = computed(() => channels.value.find((c) => c.id === activeChannelId.value))

const filteredChannels = computed(() => {
  const kw = keyword.value.trim()
  if (!kw) return channels.value
  return channels.value.filter((c) => c.channelName.includes(kw))
})

// 在线人数、成员数都来自项目成员；观察员也会出现在成员列表里
const channelHint = computed(() => {
  if (!activeChannel.value) return '请选择左侧会话'
  const projectName = projects.value.find((p) => p.projectId === projectId.value)?.projectName || ''
  return `${projectName} · ${projectMembers.value.length} 位项目成员`
})

const socket = useChatSocket(handlePush)

function handlePush(frame: ChatPushFrame) {
  if (frame.type === 'MESSAGE' && frame.messageId) {
    // 推送只带 id，正文仍需拉取：走 afterId 增量拉取，避免推送体与 REST 体两套格式
    void pullNewest(String(frame.channelId))
    return
  }
  if (frame.type === 'RECALL' && frame.messageId) {
    const hit = messages.value.find((m) => m.id === String(frame.messageId))
    if (hit) hit.isDeleted = 1
    return
  }
  if (frame.type === 'ERROR' && frame.message) {
    // 订阅失败等控制帧：提示一次即可，不要刷屏
    ElMessage.warning(frame.message)
  }
}

async function loadProjects() {
  projectLoading.value = true
  try {
    const profile = await meApi.profile()
    projects.value = profile.projectRoles || []
    // 只允许进入自己真正有项目角色的项目；本地缓存的旧项目可能已被移出
    if (!projects.value.some((p) => p.projectId === projectId.value)) {
      projectId.value = projects.value[0]?.projectId || ''
    }
  } catch (e) {
    ElMessage.error((e as HttpError).message)
    projects.value = []
  } finally {
    projectLoading.value = false
  }
}

async function loadProjectMembers() {
  if (!projectId.value) {
    projectMembers.value = []
    memberMap.value = {}
    return
  }
  try {
    const members = await projectApi.members(projectId.value)
    projectMembers.value = members
    const map: Record<string, string> = {}
    for (const member of members) {
      map[member.memberId] = member.userName
    }
    memberMap.value = map
  } catch {
    // 成员列表失败不影响读消息；名字降级为成员尾号
    projectMembers.value = []
    memberMap.value = {}
  }
}

async function loadProject() {
  if (!projectId.value) return
  if (loadedProjectId === projectId.value) return
  loadedProjectId = projectId.value
  // 项目上下文给 http 拦截器，后端据此合并项目角色权限
  localStorage.setItem('tc.activeProjectId', projectId.value)
  channels.value = []
  messages.value = []
  activeChannelId.value = ''
  await Promise.all([loadChannels(), loadProjectMembers()])
  projectLoading.value = false
}

async function loadChannels() {
  if (!projectId.value) return
  loading.value = true
  try {
    channels.value = await chatApi.channels(projectId.value)
    if (!activeChannelId.value && channels.value.length > 0) {
      await selectChannel(channels.value[0])
    }
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    loading.value = false
  }
}

async function selectChannel(channel: ChatChannelVO) {
  if (activeChannelId.value === channel.id) return
  activeChannelId.value = channel.id
  messages.value = []
  hasMore.value = false
  socket.subscribe(channel.id)
  await loadInitial()
  // 进频道即视为已读，把游标推到最新一条
  const last = messages.value[messages.value.length - 1]
  if (last) {
    await markRead(channel.id, last.id)
  }
}

async function loadInitial() {
  if (!activeChannelId.value) return
  loading.value = true
  try {
    const slice = await chatApi.messages(activeChannelId.value, { size: 30 })
    messages.value = slice.items
    hasMore.value = slice.hasMore
    rememberLast()
    await nextTick()
    scrollToBottom()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    loading.value = false
  }
}

async function loadMore() {
  const first = messages.value[0]
  if (!first) return
  loadingMore.value = true
  try {
    const slice = await chatApi.messages(activeChannelId.value, { beforeId: first.id, size: 30 })
    messages.value = [...slice.items, ...messages.value]
    hasMore.value = slice.hasMore
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    loadingMore.value = false
  }
}

// 收到推送后按 afterId 增量拉取：既拿到正文，也不会因为推送乱序而错位
async function pullNewest(channelId: string) {
  if (channelId !== activeChannelId.value) {
    // 不是当前会话：只更新未读角标，不打断当前阅读
    const target = channels.value.find((c) => c.id === channelId)
    if (target) target.unread += 1
    return
  }
  const last = messages.value[messages.value.length - 1]
  try {
    const slice = await chatApi.messages(channelId, { afterId: last?.id, size: 50 })
    if (slice.items.length === 0) return
    const exists = new Set(messages.value.map((m) => m.id))
    const fresh = slice.items.filter((m) => !exists.has(m.id))
    if (fresh.length === 0) return
    messages.value.push(...fresh)
    rememberLast()
    await nextTick()
    scrollToBottom()
    const newest = fresh[fresh.length - 1]
    await markRead(channelId, newest.id)
  } catch {
    // 增量拉取失败不提示：WS 下一次推送或用户刷新会补上
  }
}

async function send() {
  const content = draft.value.trim()
  if (!content || !activeChannelId.value) return
  sending.value = true
  const clientMsgId = `c-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`
  myClientIds.add(clientMsgId)
  try {
    const saved = await chatApi.send(activeChannelId.value, { content, clientMsgId })
    myMessageIds.add(saved.id)
    if (!messages.value.some((m) => m.id === saved.id)) {
      messages.value.push(saved)
      rememberLast()
      await nextTick()
      scrollToBottom()
    }
    draft.value = ''
    await markRead(activeChannelId.value, saved.id)
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    sending.value = false
  }
}

function onEnter(event: KeyboardEvent) {
  // Shift+Enter 换行；Enter 直接发送（与原型提示一致）
  if (event.shiftKey) return
  event.preventDefault()
  void send()
}

async function markRead(channelId: string, messageId: string) {
  try {
    await chatApi.updateReadCursor(channelId, messageId)
    const target = channels.value.find((c) => c.id === channelId)
    if (target) target.unread = 0
  } catch {
    // 已读上报失败不影响阅读
  }
}

function rememberLast() {
  const last = messages.value[messages.value.length - 1]
  if (last) lastMessageMap.value[activeChannelId.value] = last.content || '（无正文）'
}

function lastMessageOf(channelId: string): string {
  return lastMessageMap.value[channelId] || '暂无消息'
}

function isMine(msg: ChatMessageVO): boolean {
  return myMessageIds.has(msg.id) || myClientIds.has(msg.clientMsgId)
}

function senderLabel(msg: ChatMessageVO): string {
  if (isMine(msg)) return '我'
  return memberMap.value[msg.senderId] || `成员·${String(msg.senderId).slice(-4)}`
}

const AVATAR_COLORS = ['#a4553f', '#5f7566', '#8a6b40', '#6d6274', '#4f6a7d', '#7d5a58']

function avatarColor(senderId: string): string {
  const code = String(senderId).split('').reduce((sum, ch) => sum + ch.charCodeAt(0), 0)
  return AVATAR_COLORS[code % AVATAR_COLORS.length]
}

function showDaySeparator(index: number): boolean {
  if (index === 0) return true
  return dayOf(messages.value[index - 1].createTime) !== dayOf(messages.value[index].createTime)
}

function dayOf(time: string): string {
  return (time || '').slice(0, 10)
}

function dayLabel(time: string): string {
  const day = dayOf(time)
  const today = new Date().toISOString().slice(0, 10)
  return day === today ? `今天 ${day}` : day
}

function timeOf(time: string): string {
  return (time || '').slice(11, 16)
}

function scrollToBottom() {
  const el = streamRef.value
  if (el) el.scrollTop = el.scrollHeight
}

function onScroll() {
  const el = streamRef.value
  // 滚到顶部附近自动加载更早的消息（比"点按钮"更符合聊天习惯，按钮作为兜底）
  if (el && el.scrollTop < 30 && hasMore.value && !loadingMore.value) {
    void loadMore()
  }
}

watch(projectId, () => {
  if (!projects.value.length) return
  localStorage.setItem('tc.lastProjectId', projectId.value)
  void loadProject()
})

onMounted(async () => {
  socket.connect()
  await loadProjects()
  if (projectId.value) {
    await loadProject()
  } else {
    projectLoading.value = false
  }
})
</script>

<style scoped>
.chat-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
  height: 100%;
}
.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
}
.eyebrow {
  font-size: 11px;
  letter-spacing: 0.12em;
  color: var(--tc-text-muted);
}
.page-head h1 {
  margin: 4px 0 6px;
  font-size: 20px;
  color: var(--tc-text);
}
.page-head p {
  margin: 0;
  font-size: 13px;
  color: var(--tc-text-secondary);
}
.empty-card {
  padding: 40px 0;
}
.page-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}
.project-select {
  width: 190px;
}
.empty-hint {
  margin: 4px 0 16px;
  color: var(--tc-text-muted);
  font-size: 12px;
}
.project-entry {
  display: flex;
  gap: 8px;
  justify-content: center;
}
.chat-shell {
  display: grid;
  grid-template-columns: 260px 1fr 240px;
  gap: 0;
  height: calc(100vh - 210px);
  background: var(--tc-surface);
  border: 1px solid var(--tc-border);
  border-radius: 10px;
  overflow: hidden;
}
/* ---------- 会话列表 ---------- */
.chat-side {
  border-right: 1px solid var(--tc-border);
  display: flex;
  flex-direction: column;
  min-height: 0;
}
.side-head {
  padding: 12px;
  border-bottom: 1px solid var(--tc-border);
}
.side-title {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 8px;
}
.side-title span {
  font-size: 12px;
  color: var(--tc-text-muted);
}
.conv-list {
  flex: 1;
  overflow-y: auto;
  min-height: 0;
}
.conv {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  cursor: pointer;
  border-left: 3px solid transparent;
}
.conv:hover {
  background: var(--tc-bg);
}
.conv.active {
  background: var(--tc-primary-soft);
  border-left-color: var(--tc-primary);
}
.conv-av {
  width: 32px;
  height: 32px;
  border-radius: 9px;
  display: grid;
  place-items: center;
  font-size: 13px;
  color: var(--tc-text);
  background: var(--tc-surface-2);
  border: 1px solid var(--tc-border);
  flex: none;
}
.conv-body {
  flex: 1;
  min-width: 0;
}
.conv-top {
  display: flex;
  align-items: center;
  gap: 6px;
}
.conv-top b {
  font-size: 13px;
  color: var(--tc-text);
}
.conv-type {
  font-size: 11px;
  color: var(--tc-text-muted);
}
.conv-msg {
  font-size: 12px;
  color: var(--tc-text-muted);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.conv-badge {
  background: var(--tc-danger);
  color: #fff;
  font-size: 11px;
  border-radius: 9px;
  padding: 1px 6px;
}
/* ---------- 主区 ---------- */
.chat-main {
  display: flex;
  flex-direction: column;
  min-height: 0;
}
.main-head {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 14px;
  border-bottom: 1px solid var(--tc-border);
}
.head-av {
  width: 32px;
  height: 32px;
  border-radius: 9px;
  display: grid;
  place-items: center;
  color: var(--tc-accent);
  background: var(--tc-ink);
}
.head-info b {
  display: block;
  font-size: 14px;
  color: var(--tc-text);
}
.head-info span {
  font-size: 12px;
  color: var(--tc-text-muted);
}
.stream {
  flex: 1;
  overflow-y: auto;
  padding: 14px;
  background: var(--tc-bg);
  min-height: 0;
}
.load-more {
  text-align: center;
  margin-bottom: 8px;
}
.day-sep {
  text-align: center;
  margin: 10px 0;
}
.day-sep span {
  font-size: 11px;
  color: var(--tc-text-muted);
  background: rgba(148, 163, 184, 0.16);
  padding: 2px 10px;
  border-radius: 10px;
}
.sys-msg {
  text-align: center;
  margin: 8px 0;
}
.sys-msg span {
  font-size: 12px;
  color: var(--tc-text-muted);
}
.msg {
  display: flex;
  gap: 10px;
  margin-bottom: 14px;
}
.msg-av {
  width: 32px;
  height: 32px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  color: #fff;
  font-size: 13px;
  flex: none;
}
.msg-body {
  max-width: 62%;
}
.msg-name {
  font-size: 12px;
  color: var(--tc-text-secondary);
  margin-bottom: 4px;
}
.msg-bubble {
  background: var(--tc-surface);
  border: 1px solid var(--tc-border);
  border-radius: 2px 10px 10px 10px;
  padding: 9px 12px;
  font-size: 13px;
  line-height: 1.7;
  color: var(--tc-text);
  white-space: pre-wrap;
  word-break: break-word;
}
.msg-time {
  font-size: 11px;
  color: var(--tc-text-muted);
  margin-top: 4px;
}
/* 自己的消息靠右，气泡换方向 */
.msg.mine {
  flex-direction: row-reverse;
}
.msg.mine .msg-body {
  text-align: right;
}
.msg.mine .msg-bubble {
  background: var(--tc-ink);
  border-color: var(--tc-ink);
  color: var(--tc-ink-text);
  border-radius: 10px 2px 10px 10px;
  text-align: left;
}
.compose {
  border-top: 1px solid var(--tc-border);
  padding: 10px 14px 12px;
  background: var(--tc-surface);
}
.compose-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 8px;
}
.compose-hint {
  font-size: 11px;
  color: var(--tc-text-muted);
}
/* ---------- 右侧信息 ---------- */
.chat-right {
  border-left: 1px solid var(--tc-border);
  padding: 12px;
  overflow-y: auto;
}
.right-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 10px;
  font-size: 13px;
  color: var(--tc-text);
}
.right-head span {
  color: var(--tc-text-muted);
  font-size: 10.5px;
}
.right-desc {
  margin-bottom: 14px;
}
.member-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 10px 0;
  border-top: 1px solid var(--tc-border);
  border-bottom: 1px solid var(--tc-border);
}
.member-row {
  display: flex;
  align-items: center;
  gap: 8px;
}
.member-av {
  width: 26px;
  height: 26px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 50%;
  color: #fff;
  font-size: 11px;
}
.member-info b {
  display: block;
  color: var(--tc-text);
  font-size: 11.5px;
  font-weight: 500;
}
.member-info span {
  color: var(--tc-text-muted);
  font-size: 9.5px;
}
.right-tip {
  margin-top: 12px;
}
@media (max-width: 1280px) {
  .chat-shell {
    grid-template-columns: 240px 1fr;
  }
  .chat-right {
    display: none;
  }
}
</style>
