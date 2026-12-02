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
          <span aria-hidden="true">{{ collapsed ? '»' : '«' }}</span>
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
  { name: '团队概览', path: '/team/overview' },
  { name: '项目', path: '/projects' },
  { name: '项目模板', path: '/team/templates' },
  { name: '任务看板', path: '/tasks' },
  { name: '周 / 日计划', path: '/plans' },
  { name: '团队群聊', path: '/chat' },
  { name: '项目文件', path: '/files' },
  { name: '成员与席位', path: '/team/members' },
  { name: '团队设置', path: '/team/settings' },
  { name: '套餐与账单', path: '/billing' },
  { name: '客服工单', path: '/support' },
  { name: '通知中心', path: '/notices' },
  { name: '审计日志', path: '/audit' },
  { name: '导出中心', path: '/exports' },
  { name: '角色与权限', path: '/settings/roles' },
  { name: '登录设备', path: '/settings/sessions' }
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

/** 侧栏分组：先按业务域分段，再按页面职能细分，避免平台端 12 个入口挤在一个“平台”组里 */
const GROUP_ORDER = [
  '我的工作',
  '项目交付',
  '团队协作',
  '商业服务',
  '治理与审计',
  '团队设置',
  '平台运营',
  '商业财务',
  '客户服务',
  '平台治理',
  '其他'
]

function groupOf(path: string) {
  // 平台端：按“运营 / 财务 / 服务 / 治理”拆开，角色权限与审计统一进治理
  if (path.startsWith('/platform')) {
    if (/^\/platform\/(dashboard|tenants|onboarding)/.test(path)) return '平台运营'
    if (/^\/platform\/(plans|orders|refunds)/.test(path)) return '商业财务'
    if (/^\/platform\/(tickets)/.test(path)) return '客户服务'
    if (/^\/platform\/(templates|roles|permissions|menus|admins|audit)/.test(path)) return '平台治理'
    return '平台治理'
  }

  // 团队端：工作台/通知是个人入口；项目、任务、计划、文件是交付；聊天/成员/模板是协作
  if (/^\/(workbench|notices)/.test(path)) return '我的工作'
  if (/^\/(projects|tasks|plans|files|docs)/.test(path)) return '项目交付'
  if (/^\/(chat|team\/(overview|members|templates))/.test(path)) return '团队协作'
  if (/^\/(billing|support)/.test(path)) return '商业服务'
  if (/^\/(audit|exports)/.test(path)) return '治理与审计'
  if (/^\/(settings|team\/settings)/.test(path)) return '团队设置'
  if (path.startsWith('/team')) return '团队协作'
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
  [/^\/projects/, 'folder'],
  [/^\/tasks/, 'check'],
  [/^\/plans/, 'calendar'],
  [/^\/team/, 'users'],
  [/^\/notices/, 'bell'],
  [/^\/billing/, 'card'],
  [/^\/support/, 'lifebuoy'],
  [/^\/audit/, 'shield'],
  [/^\/exports/, 'download'],
  [/^\/platform/, 'building'],
  [/^\/settings/, 'sliders'],
  [/^\/files|^\/docs/, 'file'],
  [/^\/chat/, 'message']
]

function iconFor(path: string) {
  return ICONS.find(([pattern]) => pattern.test(path))?.[1] || 'dot'
}

const avatarLetter = computed(() => (userStore.displayName || 'T').slice(0, 1).toUpperCase())

const ROLE_LABEL: Record<string, string> = {
  OWNER: '组长 / 所有者',
  ADMIN: '团队管理员',
  MEMBER: '团队成员'
}

const roleLabel = computed(() => {
  if (userStore.user?.principalType === 'PLATFORM_ADMIN') return '平台账号'
  const role = userStore.teamRole
  return ROLE_LABEL[role] || role || '成员'
})

const isPlatform = computed(() => userStore.user?.principalType === 'PLATFORM_ADMIN')

// 平台账号没有 /workbench 权限，品牌位必须回平台首屏，否则点一次弹一次 403。
const homePath = computed(() => (isPlatform.value ? '/platform/dashboard' : '/workbench'))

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

/* ---------- 侧栏：一块墨色，靠一条珊瑚短线标位置 ---------- */
.aside {
  display: flex;
  flex-direction: column;
  width: 232px;
  flex: none;
  background: var(--tc-ink);
  color: var(--tc-ink-text);
  transition: width 180ms ease;
  overflow: hidden;
}

.aside.collapsed {
  width: 68px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: 64px;
  padding: 0 16px;
  color: var(--tc-ink-text);
  text-decoration: none;
}

.mark {
  width: 30px;
  height: 30px;
  flex: none;
  display: grid;
  place-items: center;
  border: 1px solid var(--tc-ink-muted);
  border-radius: 7px;
  color: var(--tc-accent);
  font-family: var(--tc-font-figure);
  font-size: 15px;
  font-weight: 500;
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
  padding: 6px 10px 16px;
  overflow-y: auto;
}

.nav-group + .nav-group {
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px solid rgba(255, 255, 255, 0.07);
}

.nav-label {
  margin: 0 0 4px;
  padding: 0 8px;
  color: color-mix(in oklab, var(--tc-ink-muted) 72%, transparent);
  font-size: 10.5px;
  font-weight: 500;
}

.nav-item {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
  height: 36px;
  padding: 0 8px;
  border-radius: 6px;
  color: color-mix(in oklab, var(--tc-ink-text) 76%, transparent);
  font-size: 13px;
  text-decoration: none;
  transition: background-color 150ms ease, color 150ms ease;
}

.nav-item:hover {
  background: color-mix(in oklab, var(--tc-ink-text) 7%, transparent);
  color: var(--tc-ink-text);
}

.nav-item.active {
  background: color-mix(in oklab, var(--tc-ink-text) 9%, transparent);
  color: var(--tc-ink-text);
}

.nav-item.active::before {
  content: '';
  position: absolute;
  top: 9px;
  bottom: 9px;
  left: -10px;
  width: 2px;
  border-radius: 0 2px 2px 0;
  background: var(--tc-accent);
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
  border-top: 1px solid color-mix(in oklab, var(--tc-ink-text) 10%, transparent);
}

.demo-badge {
  color: var(--tc-ink-muted);
  font-size: 10.5px;
}

.collapse-btn {
  width: 26px;
  height: 26px;
  flex: none;
  border: 1px solid color-mix(in oklab, var(--tc-ink-text) 18%, transparent);
  border-radius: 5px;
  background: transparent;
  color: var(--tc-ink-muted);
  font-size: 12px;
  line-height: 1;
  cursor: pointer;
}

.collapse-btn:hover {
  border-color: var(--tc-ink-muted);
  color: var(--tc-ink-text);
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
  height: 56px;
  flex: none;
  padding: 0 26px;
  border-bottom: 1px solid var(--tc-border);
  background: color-mix(in oklab, var(--tc-bg) 72%, var(--tc-surface));
}

.crumb {
  display: flex;
  align-items: baseline;
  gap: 8px;
  min-width: 0;
  font-size: 12.5px;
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
  gap: 18px;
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
  padding: 3px 4px;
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
  width: 30px;
  height: 30px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  background: var(--tc-surface-2);
  border: 1px solid var(--tc-border);
  color: var(--tc-text);
  font-size: 12px;
  font-weight: 600;
}

.user-meta {
  display: flex;
  flex-direction: column;
  line-height: 1.25;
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
  padding: 26px 28px 44px;
  overflow-y: auto;
  background: var(--tc-bg);
}

.stage {
  width: 100%;
  max-width: 1360px;
  margin: 0 auto;
}

@media (max-width: 960px) {
  .aside {
    width: 68px;
  }
  .aside .brand-text,
  .aside .nav-label,
  .aside .nav-text,
  .aside .demo-badge {
    display: none;
  }
  .main {
    padding: 18px 16px 32px;
  }
  .today {
    display: none;
  }
}
</style>
