<template>
  <el-container class="layout">
    <el-aside width="232px" class="aside">
      <div class="logo">
        <div class="logo-mark">T</div>
        <div>
          <div class="logo-name">TeamTask</div>
          <div class="logo-sub">平台管理端</div>
        </div>
      </div>
      <el-menu :default-active="route.path" router class="menu dark-menu">
        <el-menu-item index="/platform/dashboard">
          <el-icon><Odometer /></el-icon><span>数据看板</span>
        </el-menu-item>
        <el-menu-item index="/platform/tenants">
          <el-icon><OfficeBuilding /></el-icon><span>租户管理</span>
        </el-menu-item>
        <el-menu-item index="/platform/packages">
          <el-icon><Box /></el-icon><span>套餐管理</span>
        </el-menu-item>
        <el-menu-item index="/platform/orders">
          <el-icon><Tickets /></el-icon><span>订单管理</span>
        </el-menu-item>
        <el-menu-item index="/platform/refunds">
          <el-icon><RefreshLeft /></el-icon><span>退款管理</span>
        </el-menu-item>
      </el-menu>
      <div class="aside-footer">
        <div class="tiny">多租户 SaaS 管理后台</div>
        <div class="tiny">v0.0.1</div>
      </div>
    </el-aside>

    <el-container>
      <el-header class="header">
        <div class="flex-center">
          <span class="crumb">平台管理</span>
          <el-icon class="crumb-sep"><ArrowRight /></el-icon>
          <span class="crumb-current">{{ pageTitle }}</span>
        </div>
        <div class="flex-center">
          <el-tag type="success" effect="plain" round size="small">平台超级管理员</el-tag>
          <el-dropdown @command="onCommand">
            <span class="user-chip">
              <el-avatar :size="30" class="avatar">{{ (auth.user?.nickname || 'A').slice(0, 1) }}</el-avatar>
              <span>{{ auth.user?.nickname || auth.user?.username }}</span>
              <el-icon><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="logout">退出登录</el-dropdown-item>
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
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const route = useRoute()
const auth = useAuthStore()

const titles: Record<string, string> = {
  '/platform/dashboard': '数据看板',
  '/platform/tenants': '租户管理',
  '/platform/packages': '套餐管理',
  '/platform/orders': '订单管理',
  '/platform/refunds': '退款管理'
}
const pageTitle = computed(() => titles[route.path] || '平台管理')

const onCommand = (command: string) => {
  if (command === 'logout') {
    auth.logout()
  }
}
</script>

<style scoped>
.layout {
  min-height: 100vh;
}
.aside {
  background: linear-gradient(180deg, #0b1220 0%, #101b30 55%, #0e1729 100%);
  color: #fff;
  display: flex;
  flex-direction: column;
  padding: 20px 14px;
  position: sticky;
  top: 0;
  height: 100vh;
}
.logo {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 4px 8px 20px;
}
.logo-mark {
  width: 38px;
  height: 38px;
  border-radius: 11px;
  background: linear-gradient(135deg, #60a5fa, #2563eb);
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 800;
  font-size: 19px;
  box-shadow: 0 8px 22px rgba(37, 99, 235, 0.35);
}
.logo-name {
  font-weight: 750;
  font-size: 16px;
  letter-spacing: -0.02em;
}
.logo-sub {
  font-size: 11px;
  color: rgba(255, 255, 255, 0.5);
  margin-top: 2px;
}
.menu {
  border-right: none;
  background: transparent;
  flex: 1;
}
.dark-menu :deep(.el-menu-item) {
  color: rgba(255, 255, 255, 0.68);
  border-radius: 10px;
  margin-bottom: 4px;
  height: 44px;
}
.dark-menu :deep(.el-menu-item:hover) {
  background: rgba(255, 255, 255, 0.06);
  color: #fff;
}
.dark-menu :deep(.el-menu-item.is-active) {
  background: linear-gradient(90deg, rgba(37, 99, 235, 0.9), rgba(37, 99, 235, 0.55));
  color: #fff;
  box-shadow: 0 8px 20px rgba(37, 99, 235, 0.25);
}
.aside-footer {
  padding: 12px 10px;
  color: rgba(255, 255, 255, 0.35);
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.header {
  height: 64px;
  background: #fff;
  border-bottom: 1px solid var(--app-border);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 24px;
  position: sticky;
  top: 0;
  z-index: 10;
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
.user-chip {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  font-size: 13px;
  color: #334155;
  outline: none;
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
</style>
