<template>
  <div class="layout">
    <!-- 侧栏：菜单来自 /api/users/me/menus；接口未就绪时回退到静态菜单，保证页面能打开 -->
    <aside class="aside" :class="{ collapsed }">
      <router-link :to="homePath" class="brand" :aria-label="isPlatform ? '回到平台首页' : '回到工作台'">
        <span class="mark">T</span>
        <span v-show="!collapsed" class="brand-text">
          <strong>TeamCollab</strong>
          <small>{{ isPlatform ? '平台运营工作台' : '团队协作工作台' }}</small>
        </span>
      </router-link>

      <nav class="nav" aria-label="主导航">
        <div v-for="group in navGroups" :key="group.label" class="nav-group">
          <p v-show="!collapsed" class="nav-label">{{ group.label }}</p>
          <router-link
            v-for="item in group.items"
            :key="item.path"
            :to="item.path"
            class="nav-item"
            :class="{ active: isActive(item.path) }"
            :title="item.name"
          >
            <NavGlyph :name="iconFor(item.path)" />
            <span v-show="!collapsed" class="nav-text">{{ item.name }}</span>
          </router-link>
        </div>
      </nav>

      <div class="aside-foot">
        <span v-show="!collapsed" class="demo-badge">本地演示</span>
        <button
          type="button"
          class="collapse-btn"
          :aria-label="collapsed ? '展开侧栏' : '收起侧栏'"
          :title="collapsed ? '展开侧栏' : '收起侧栏'"
          @click="collapsed = !collapsed"
        >
          <svg
            viewBox="0 0 16 16"
            width="14"
            height="14"
            fill="none"
            stroke="currentColor"
            stroke-width="1.5"
            stroke-linecap="round"
            stroke-linejoin="round"
            aria-hidden="true"
            :class="{ flipped: collapsed }"
          >
            <path d="M10 3 5 8l5 5" />
          </svg>
        </button>
      </div>
    </aside>

    <div class="shell">
      <header class="header">
        <div class="crumb">
          <span class="crumb-group">{{ currentGroup }}</span>
          <span class="crumb-sep" aria-hidden="true">/</span>
          <span class="crumb-page">{{ pageTitle }}</span>
        </div>

        <div class="right">
          <span class="today fig">{{ today }}</span>

          <el-select
            v-if="userStore.teams.length > 1"
            :model-value="userStore.currentTenantId"
            size="small"
            class="tenant-select"
            @change="onSwitchTenant"
          >
            <el-option
              v-for="t in userStore.teams"
              :key="t.tenantId"
              :label="t.name"
              :value="t.tenantId"
            />
          </el-select>

          <el-dropdown trigger="click" @command="onCommand">
            <button type="button" class="user">
              <span class="avatar">{{ avatarLetter }}</span>
              <span class="user-meta">
                <strong>{{ userStore.displayName }}</strong>
                <small>{{ roleLabel }}</small>
              </span>
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="sessions">登录设备</el-dropdown-item>
                <el-dropdown-item command="security">账号安全</el-dropdown-item>
                <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main class="main">
        <div class="stage">
          <router-view v-slot="{ Component }">
            <component :is="Component" />
          </router-view>
        </div>
      </main>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { usePermissionStore } from '@/stores/permission'
import NavGlyph from '@/components/layout/NavGlyph.vue'

/**
 * 默认布局：墨色侧栏 + 暖纸内容区，全项目只有这一份。
 *
 * 菜单优先用后端返回的树（按角色裁剪），拿不到时用静态兜底，
 * 避免"权限接口还没好，页面全打不开"。
 */
const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const permStore = usePermissionStore()

const collapsed = ref(false)

const pageTitle = computed(() => (route.meta.title as string) || '')
const today = computed(() => {
  const now = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  const week = ['日', '一', '二', '三', '四', '五', '六'][now.getDay()]
  return `${pad(now.getMonth() + 1)}-${pad(now.getDate())} 周${week}`
})

const FALLBACK_NAV = [
  { name: '工作台', path: '/workbench' },
  { name: '计划', path: '/plans' },
  { name: '通知中心', path: '/notices' },
  { name: '项目', path: '/projects' },
  { name: '任务看板', path: '/tasks' },
  { name: '团队群聊', path: '/chat' },
  { name: '团队成员', path: '/team/members' },
  { name: '客服工单', path: '/support' }
]

const flatNav = computed(() => {
  const tree = permStore.menus
  if (!tree || tree.length === 0) return FALLBACK_NAV

  // 后端菜单树 → 扁平列表（阶段 0 不做多级折叠，够用即可）
  const flat: Array<{ name: string; path: string }> = []
  const walk = (nodes: typeof tree) => {
    nodes.forEach((n) => {
      if (n.path && n.visible !== false) flat.push({ name: n.name, path: n.path })
      if (n.children?.length) walk(n.children)
    })
  }
  walk(tree)
  return flat.length ? flat : FALLBACK_NAV
})

/** 侧栏分组：团队三段、平台三段，最多三个入口一组，避免层级糊成一片 */
const GROUP_ORDER = [
  '我的工作',
  '项目交付',
  '团队协作',
  '平台运营',
  '平台治理',
  '客户服务',
  '其他'
]

function groupOf(path: string) {
  if (path.startsWith('/platform')) {
    if (/^\/platform\/(tenants|orders)/.test(path)) return '平台运营'
    if (/^\/platform\/(tickets)/.test(path)) return '客户服务'
    return '平台治理'
  }

  if (/^\/(workbench|plans|notices)/.test(path)) return '我的工作'
  if (/^\/(projects|tasks)/.test(path)) return '项目交付'
  if (/^\/(chat|support|team\/|billing)/.test(path)) return '团队协作'
  return '其他'
}

const navGroups = computed(() => {
  const buckets = new Map<string, Array<{ name: string; path: string }>>()
  flatNav.value.forEach((item) => {
    const key = groupOf(item.path)
    if (!buckets.has(key)) buckets.set(key, [])
    buckets.get(key)!.push(item)
  })
  return GROUP_ORDER.filter((label) => buckets.has(label)).map((label) => ({
    label,
    items: buckets.get(label)!
  }))
})

const currentGroup = computed(() => groupOf(route.path))

/** 选中态按前缀判断，/projects/123 也能点亮"项目" */
function isActive(path: string) {
  return route.path === path || route.path.startsWith(`${path}/`)
}

const ICONS: Array<[RegExp, string]> = [
  [/^\/workbench/, 'home'],
  [/^\/projects\/[^/]+\/roles/, 'shield'],
  [/^\/projects/, 'folder'],
  [/^\/tasks/, 'check'],
  [/^\/plans/, 'calendar'],
  [/^\/team\/roles/, 'shield'],
  [/^\/team/, 'users'],
  [/^\/notices/, 'bell'],
  [/^\/support/, 'lifebuoy'],
  [/^\/chat/, 'message'],
  [/^\/billing/, 'card'],
  [/^\/platform\/orders/, 'card'],
  [/^\/platform\/roles/, 'shield'],
  [/^\/platform\/permissions/, 'sliders'],
  [/^\/platform\/menus/, 'file'],
  [/^\/platform/, 'building'],
  [/^\/settings/, 'sliders']
]

function iconFor(path: string) {
  return ICONS.find(([pattern]) => pattern.test(path))?.[1] || 'dot'
}

const avatarLetter = computed(() => (userStore.displayName || 'T').slice(0, 1).toUpperCase())

const ROLE_LABEL: Record<string, string> = {
  OWNER: '组长',
  MEMBER: '成员'
}

const roleLabel = computed(() => {
  if (userStore.user?.principalType === 'PLATFORM_ADMIN') return '平台账号'
  const role = userStore.teamRole
  return ROLE_LABEL[role] || role || '成员'
})

const isPlatform = computed(() => userStore.user?.principalType === 'PLATFORM_ADMIN')

// 平台账号没有 /workbench 权限，品牌位必须回平台首屏，否则点一次弹一次 403。
const homePath = computed(() => (isPlatform.value ? '/platform/tenants' : '/workbench'))

async function onSwitchTenant(tenantId: string) {
  await userStore.switchTenant(tenantId)
  ElMessage.success('已切换团队')
  // 切团队后权限变了，回工作台避免停在无权限页面
  router.push('/workbench')
}

async function onCommand(command: string) {
  if (command === 'logout') {
    await userStore.logout()
    permStore.reset()
    router.replace('/login')
    return
  }
  if (command === 'sessions') {
    router.push('/settings/sessions')
    return
  }
  if (command === 'password' || command === 'security') {
    router.push('/settings/security')
  }
}
</script>

<style scoped>
.layout {
  display: flex;
  height: 100vh;
  min-width: 0;
  background: var(--tc-bg);
}

/* ---------- 侧栏：深石墨底，信号蓝只标当前项 ---------- */
.aside {
  display: flex;
  flex-direction: column;
  width: 236px;
  flex: none;
  background: var(--tc-ink);
  color: var(--tc-ink-text);
  transition: width 180ms ease;
  overflow: hidden;
}

.aside.collapsed {
  width: 64px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: 64px;
  padding: 0 16px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.06);
  color: var(--tc-ink-text);
  text-decoration: none;
}

.mark {
  width: 29px;
  height: 29px;
  flex: none;
  display: grid;
  place-items: center;
  border: 0;
  border-radius: 7px;
  background: var(--tc-primary);
  color: #ffffff;
  font-family: var(--tc-font-body);
  font-size: 14px;
  font-weight: 700;
}

.brand-text {
  min-width: 0;
  display: flex;
  flex-direction: column;
  line-height: 1.25;
}

.brand-text strong {
  font-size: 14px;
  font-weight: 600;
  letter-spacing: -0.01em;
}

.brand-text small {
  margin-top: 2px;
  color: var(--tc-ink-muted);
  font-size: 10.5px;
}

.nav {
  flex: 1;
  min-height: 0;
  padding: 12px 10px 16px;
  overflow-y: auto;
}

.nav-group + .nav-group {
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px solid rgba(255, 255, 255, 0.06);
}

.nav-label {
  margin: 0 0 5px;
  padding: 0 10px;
  color: #667085;
  font-size: 10.5px;
  font-weight: 500;
  letter-spacing: 0.03em;
}

.nav-item {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
  height: 36px;
  padding: 0 10px;
  border-radius: 6px;
  color: var(--tc-ink-muted);
  font-size: 13px;
  text-decoration: none;
  transition: background-color 150ms ease, color 150ms ease;
}

.nav-item:hover {
  background: rgba(255, 255, 255, 0.05);
  color: var(--tc-ink-text);
}

.nav-item.active {
  background: rgba(37, 99, 235, 0.16);
  color: #ffffff;
}

.nav-item.active :deep(.glyph) {
  color: var(--tc-accent);
}

.nav-text {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.aside-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 12px 16px;
  border-top: 1px solid rgba(255, 255, 255, 0.06);
}

.demo-badge {
  color: #667085;
  font-size: 10.5px;
}

.collapse-btn {
  width: 26px;
  height: 26px;
  flex: none;
  display: grid;
  place-items: center;
  border: 1px solid rgba(255, 255, 255, 0.14);
  border-radius: 6px;
  background: transparent;
  color: var(--tc-ink-muted);
  cursor: pointer;
}

.collapse-btn:hover {
  border-color: rgba(255, 255, 255, 0.28);
  color: var(--tc-ink-text);
}

.collapse-btn svg {
  transition: transform 180ms ease;
}

.collapse-btn svg.flipped {
  transform: rotate(180deg);
}

/* ---------- 顶栏与内容 ---------- */
.shell {
  display: flex;
  flex-direction: column;
  min-width: 0;
  flex: 1;
}

.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  height: 60px;
  flex: none;
  padding: 0 28px;
  border-bottom: 1px solid var(--tc-border);
  background: var(--tc-surface);
}

.crumb {
  display: flex;
  align-items: baseline;
  gap: 8px;
  min-width: 0;
  font-size: 12px;
}

.crumb-group {
  color: var(--tc-text-muted);
}

.crumb-sep {
  color: var(--tc-border-strong);
}

.crumb-page {
  color: var(--tc-text);
  font-weight: 500;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.right {
  display: flex;
  align-items: center;
  gap: 16px;
  flex: none;
}

.today {
  color: var(--tc-text-muted);
  font-size: 11.5px;
}

.tenant-select {
  width: 150px;
}

.user {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 3px 5px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: inherit;
  cursor: pointer;
  text-align: left;
}

.user:hover {
  background: var(--tc-surface-2);
}

.avatar {
  width: 28px;
  height: 28px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  background: var(--tc-primary-soft);
  border: 0;
  color: #1d4ed8;
  font-size: 11.5px;
  font-weight: 600;
}

.user-meta {
  display: flex;
  flex-direction: column;
  line-height: 1.2;
}

.user-meta strong {
  max-width: 120px;
  overflow: hidden;
  color: var(--tc-text);
  font-size: 12.5px;
  font-weight: 500;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-meta small {
  color: var(--tc-text-muted);
  font-size: 10.5px;
}

.main {
  flex: 1;
  min-height: 0;
  padding: 26px 32px 48px;
  overflow-y: auto;
  background: var(--tc-bg);
}

.stage {
  width: 100%;
  max-width: 1400px;
  margin: 0 auto;
}

@media (max-width: 960px) {
  .aside {
    width: 64px;
  }
  .aside .brand-text,
  .aside .nav-label,
  .aside .nav-text,
  .aside .demo-badge {
    display: none;
  }
  .main {
    padding: 20px 18px 36px;
  }
  .header {
    padding: 0 18px;
  }
  .today {
    display: none;
  }
}
</style>
