<template>
  <el-container class="layout">
    <el-aside :width="collapsed ? '76px' : '240px'" class="aside">
      <div class="logo">
        <div class="logo-mark">T</div>
        <div v-if="!collapsed" class="logo-text">
          <div class="logo-name">TeamTask</div>
          <div class="logo-sub ellipsis">{{ auth.user?.tenantName || '团队协作' }}</div>
        </div>
      </div>
      <el-menu
        :default-active="route.path"
        :collapse="collapsed"
        :collapse-transition="false"
        router
        class="menu"
      >
        <el-menu-item index="/app/dashboard">
          <el-icon><Odometer /></el-icon><template #title>工作台</template>
        </el-menu-item>
        <el-menu-item index="/app/tasks">
          <el-icon><List /></el-icon><template #title>我的任务</template>
        </el-menu-item>
        <el-menu-item index="/app/projects">
          <el-icon><Folder /></el-icon><template #title>项目</template>
        </el-menu-item>
        <el-menu-item index="/app/kanban">
          <el-icon><Grid /></el-icon><template #title>看板</template>
        </el-menu-item>
        <el-menu-item index="/app/chat">
          <el-icon><ChatDotRound /></el-icon><template #title>群聊</template>
        </el-menu-item>
        <el-menu-item index="/app/files">
          <el-icon><Files /></el-icon><template #title>资料库</template>
        </el-menu-item>
        <el-menu-item index="/app/stats">
          <el-icon><DataAnalysis /></el-icon><template #title>统计</template>
        </el-menu-item>
        <template v-if="auth.isAdmin">
          <div v-if="!collapsed" class="menu-group">团队管理</div>
          <el-menu-item index="/app/members">
            <el-icon><User /></el-icon><template #title>成员管理</template>
          </el-menu-item>
          <el-menu-item index="/app/org">
            <el-icon><OfficeBuilding /></el-icon><template #title>组织架构</template>
          </el-menu-item>
          <el-menu-item index="/app/dict">
            <el-icon><Collection /></el-icon><template #title>字典维护</template>
          </el-menu-item>
          <el-menu-item index="/app/billing">
            <el-icon><Wallet /></el-icon><template #title>套餐账单</template>
          </el-menu-item>
        </template>
        <el-menu-item index="/app/profile">
          <el-icon><Setting /></el-icon><template #title>个人中心</template>
        </el-menu-item>
      </el-menu>
    </el-aside>

    <el-container>
      <el-header class="header">
        <div class="flex-center">
          <el-button text class="collapse-btn" @click="collapsed = !collapsed">
            <el-icon :size="18"><Fold v-if="!collapsed" /><Expand v-else /></el-icon>
          </el-button>
          <span class="crumb">团队协作</span>
          <el-icon class="crumb-sep"><ArrowRight /></el-icon>
          <span class="crumb-current">{{ pageTitle }}</span>
        </div>
        <div class="flex-center">
          <el-popover placement="bottom-end" :width="360" trigger="click" @show="loadNotifications">
            <template #reference>
              <el-badge :value="unread" :hidden="!unread" :max="99" class="bell">
                <el-button circle text>
                  <el-icon :size="18"><Bell /></el-icon>
                </el-button>
              </el-badge>
            </template>
            <div class="notice-head">
              <span>站内通知</span>
              <el-button link type="primary" size="small" @click="readAll">全部已读</el-button>
            </div>
            <div class="notice-list">
              <div
                v-for="item in notifications"
                :key="item.id"
                class="notice-item"
                :class="{ unread: !item.isRead }"
                @click="readOne(item)"
              >
                <div class="notice-title">{{ item.title }}</div>
                <div class="notice-content">{{ item.content }}</div>
                <div class="tiny muted">{{ item.createdAt }}</div>
              </div>
              <el-empty v-if="!notifications.length" description="暂无通知" :image-size="60" />
            </div>
          </el-popover>
          <el-dropdown @command="onCommand">
            <span class="user-chip">
              <el-avatar :size="30" class="avatar">{{ (auth.user?.nickname || 'U').slice(0, 1) }}</el-avatar>
              <span class="user-name">{{ auth.user?.nickname || auth.user?.username }}</span>
              <el-tag v-if="auth.user?.role" size="small" effect="plain" round>{{ roleLabel }}</el-tag>
              <el-icon><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">个人中心</el-dropdown-item>
                <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>
      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { tenantApi } from '@/api'
import { useAuthStore } from '@/stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const collapsed = ref(false)
const unread = ref(0)
const notifications = ref<any[]>([])
let timer: number | undefined

const titles: Record<string, string> = {
  '/app/dashboard': '工作台',
  '/app/tasks': '我的任务',
  '/app/projects': '项目',
  '/app/kanban': '看板',
  '/app/chat': '群聊',
  '/app/files': '资料库',
  '/app/stats': '统计',
  '/app/members': '成员管理',
  '/app/org': '组织架构',
  '/app/dict': '字典维护',
  '/app/billing': '套餐账单',
  '/app/profile': '个人中心'
}
const pageTitle = computed(() => {
  if (route.path.startsWith('/app/projects/')) return '项目详情'
  return titles[route.path] || '工作台'
})
const roleLabel = computed(() => ({ OWNER: '所有者', ADMIN: '管理员', MEMBER: '成员' }[auth.user?.role] || '成员'))

const loadUnread = async () => {
  try {
    unread.value = await tenantApi.unreadCount()
  } catch {
    // ignore
  }
}

const loadNotifications = async () => {
  notifications.value = await tenantApi.notifications()
}

const readOne = async (item: any) => {
  if (!item.isRead) {
    await tenantApi.readNotification(item.id)
    item.isRead = true
    await loadUnread()
  }
}

const readAll = async () => {
  await tenantApi.readAllNotifications()
  ElMessage.success('已全部标记为已读')
  await Promise.all([loadUnread(), loadNotifications()])
}

const onCommand = (command: string) => {
  if (command === 'logout') {
    auth.logout()
  } else if (command === 'profile') {
    router.push('/app/profile')
  }
}

onMounted(() => {
  loadUnread()
  timer = window.setInterval(loadUnread, 30000)
})

onBeforeUnmount(() => {
  if (timer) window.clearInterval(timer)
})
</script>

<style scoped>
.layout {
  min-height: 100vh;
}
.aside {
  background: #fff;
  border-right: 1px solid var(--app-border);
  display: flex;
  flex-direction: column;
  padding: 18px 12px;
  position: sticky;
  top: 0;
  height: 100vh;
  transition: width 0.2s ease;
  overflow: hidden;
}
.logo {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 2px 8px 18px;
}
.logo-mark {
  width: 38px;
  height: 38px;
  border-radius: 11px;
  background: linear-gradient(135deg, #60a5fa, #2563eb);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 800;
  font-size: 19px;
  flex-shrink: 0;
  box-shadow: 0 8px 20px rgba(37, 99, 235, 0.25);
}
.logo-text {
  min-width: 0;
}
.logo-name {
  font-weight: 750;
  font-size: 16px;
  letter-spacing: -0.02em;
}
.logo-sub {
  font-size: 11px;
  color: var(--app-muted);
  margin-top: 1px;
}
.menu {
  border-right: none;
  flex: 1;
  background: transparent;
}
.menu :deep(.el-menu-item) {
  border-radius: 10px;
  height: 44px;
  margin-bottom: 3px;
  color: #475569;
}
.menu :deep(.el-menu-item:hover) {
  background: #f1f5f9;
}
.menu :deep(.el-menu-item.is-active) {
  background: #edf3ff;
  color: #1d4ed8;
  font-weight: 650;
}
.menu-group {
  font-size: 11px;
  color: #94a3b8;
  padding: 14px 12px 6px;
  letter-spacing: 0.04em;
}
.header {
  height: 64px;
  background: #fff;
  border-bottom: 1px solid var(--app-border);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 20px;
  position: sticky;
  top: 0;
  z-index: 10;
}
.collapse-btn {
  margin-right: 4px;
}
.crumb {
  color: var(--app-muted);
  font-size: 13px;
}
.crumb-sep {
  color: #cbd5e1;
  font-size: 12px;
}
.crumb-current {
  font-weight: 650;
  font-size: 14px;
}
.bell {
  margin-right: 14px;
}
.user-chip {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  font-size: 13px;
  color: #334155;
  outline: none;
}
.user-name {
  max-width: 100px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.avatar {
  background: linear-gradient(135deg, #60a5fa, #2563eb);
  font-weight: 700;
}
.main {
  padding: 0;
  background: var(--app-bg);
  min-height: calc(100vh - 64px);
}
.notice-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 650;
  font-size: 14px;
  padding-bottom: 8px;
  border-bottom: 1px solid var(--app-border);
}
.notice-list {
  max-height: 380px;
  overflow-y: auto;
}
.notice-item {
  padding: 10px 8px;
  border-bottom: 1px solid #f1f5f9;
  cursor: pointer;
  border-radius: 8px;
}
.notice-item:hover {
  background: #f8fafc;
}
.notice-item.unread .notice-title::before {
  content: '';
  display: inline-block;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #2563eb;
  margin-right: 6px;
  vertical-align: middle;
}
.notice-title {
  font-size: 13px;
  font-weight: 600;
  color: #1e293b;
}
.notice-content {
  font-size: 12px;
  color: var(--app-muted);
  margin: 3px 0;
  line-height: 1.5;
}
</style>
