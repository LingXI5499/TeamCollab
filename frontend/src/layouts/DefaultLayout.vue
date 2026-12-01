<template>
  <el-container class="layout">
    <!-- 侧栏：菜单来自 /api/users/me/menus；接口未就绪时回退到静态菜单，保证页面能打开 -->
    <el-aside :width="collapsed ? '64px' : '220px'" class="aside">
      <div class="brand">
        <span class="logo">T</span>
        <span v-show="!collapsed" class="brand-name">TeamCollab</span>
      </div>

      <el-menu :collapse="collapsed" :default-active="activePath" router class="menu">
        <el-menu-item v-for="item in navItems" :key="item.path" :index="item.path">
          <span>{{ item.name }}</span>
        </el-menu-item>
      </el-menu>
    </el-aside>

    <el-container>
      <el-header class="header">
        <div class="left">
          <el-button text @click="collapsed = !collapsed">{{ collapsed ? '»' : '«' }}</el-button>
          <span class="title">{{ pageTitle }}</span>
        </div>

        <div class="right">
          <el-select
            v-if="userStore.teams.length > 1"
            :model-value="userStore.currentTenantId"
            size="small"
            style="width: 160px"
            @change="onSwitchTenant"
          >
            <el-option
              v-for="t in userStore.teams"
              :key="t.tenantId"
              :label="t.name"
              :value="t.tenantId"
            />
          </el-select>

          <el-dropdown @command="onCommand">
            <span class="user">
              {{ userStore.displayName }}
              <el-tag v-if="userStore.teamRole" size="small" type="info">{{ userStore.teamRole }}</el-tag>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="sessions">登录设备</el-dropdown-item>
                <el-dropdown-item command="security">账号安全</el-dropdown-item>
                <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>

      <el-main class="main">
        <router-view v-slot="{ Component }">
          <component :is="Component" />
        </router-view>
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { usePermissionStore } from '@/stores/permission'

/**
 * 默认布局：侧栏 + 顶栏 + 内容区，全项目只有这一份。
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
const activePath = computed(() => route.path)

const FALLBACK_NAV = [
  { name: '工作台', path: '/workbench' },
  { name: '项目', path: '/projects' },
  { name: '任务看板', path: '/tasks' },
  { name: '周 / 日计划', path: '/plans' },
  { name: '团队群聊', path: '/chat' },
  { name: '项目文件', path: '/files' },
  { name: '成员与席位', path: '/team/members' },
  { name: '套餐与账单', path: '/billing' },
  { name: '客服工单', path: '/support' },
  { name: '通知中心', path: '/notices' },
  { name: '审计日志', path: '/audit' },
  { name: '导出中心', path: '/exports' },
  { name: '角色与权限', path: '/settings/roles' },
  { name: '登录设备', path: '/settings/sessions' }
]

const navItems = computed(() => {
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
  height: 100vh;
}
.aside {
  background: #1e293b;
  transition: width 0.2s;
  overflow: hidden;
}
.brand {
  height: 56px;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 18px;
  color: #e2e8f0;
  font-weight: 600;
}
.logo {
  width: 26px;
  height: 26px;
  border-radius: 8px;
  background: linear-gradient(135deg, #7c6cff, #5eead4);
  color: #0f172a;
  display: grid;
  place-items: center;
  font-size: 14px;
  flex: none;
}
.menu {
  border-right: none;
  background: transparent;
}
.menu :deep(.el-menu-item) {
  color: #94a3b8;
}
.menu :deep(.el-menu-item.is-active) {
  color: #fff;
  background: rgba(124, 108, 255, 0.18);
}
.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid #e5e7eb;
  background: #fff;
}
.left {
  display: flex;
  align-items: center;
  gap: 8px;
}
.title {
  font-size: 14px;
  font-weight: 600;
  color: #1e293b;
}
.right {
  display: flex;
  align-items: center;
  gap: 14px;
}
.user {
  display: flex;
  align-items: center;
  gap: 6px;
  cursor: pointer;
  font-size: 13px;
  color: #334155;
}
.main {
  background: #f8fafc;
  padding: 18px;
}
</style>
