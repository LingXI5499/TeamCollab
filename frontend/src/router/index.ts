import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { setupGuards } from './guards'

/**
 * 路由表：核心交付闭环 + 订单 + 三域 RBAC。
 *
 * 团队：工作台 / 项目 / 任务 / 计划 / 群聊 / 成员 / 角色权限 / 通知 / 客服 / 订单
 * 平台：租户 / 订单 / 平台账号 / 角色 / 权限 / 菜单 / 工单
 *
 * 项目模板、退款、发票、文件、文档、审计、导出已下线，不要在路由表里重新加回来。
 */
const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/auth/LoginPage.vue'),
    meta: { requiresAuth: false, title: '登录' }
  },
  {
    path: '/register',
    redirect: '/login'
  },
  {
    path: '/invite/:token',
    name: 'InvitationAccept',
    component: () => import('@/views/auth/InvitationAccept.vue'),
    meta: { requiresAuth: false, title: '接受邀请' }
  },
  {
    path: '/403',
    name: 'Forbidden',
    component: () => import('@/views/error/Forbidden.vue'),
    meta: { title: '无权限' }
  },
  {
    path: '/tenant-blocked',
    name: 'TenantBlocked',
    component: () => import('@/views/error/TenantBlocked.vue'),
    meta: { title: '团队不可用' }
  },
  {
    path: '/',
    component: () => import('@/layouts/DefaultLayout.vue'),
    redirect: '/workbench',
    children: [
      {
        path: 'workbench',
        name: 'WorkbenchHome',
        component: () => import('@/views/workbench/WorkbenchHome.vue'),
        meta: { title: '工作台' }
      },
      {
        path: 'projects/create',
        name: 'ProjectCreateWizard',
        component: () => import('@/views/project/ProjectCreateWizard.vue'),
        meta: { title: '新建项目', perm: 'team:project:create' }
      },
      {
        path: 'projects',
        name: 'ProjectList',
        component: () => import('@/views/project/ProjectList.vue'),
        meta: { title: '项目', perm: 'team:project:view' }
      },
      {
        path: 'projects/:id/roles',
        redirect: '/projects'
      },
      {
        path: 'tasks',
        name: 'ProjectTaskBoard',
        component: () => import('@/views/task/ProjectTaskBoard.vue'),
        meta: { title: '任务看板', perm: ['project:task:view', 'team:task:view'] }
      },
      {
        path: 'tasks/mine',
        redirect: '/tasks'
      },
      {
        path: 'plans',
        name: 'PlanWeek',
        component: () => import('@/views/plan/PlanWeek.vue'),
        meta: { title: '计划', perm: ['project:plan:view', 'team:plan:view'] }
      },
      {
        path: 'team/members',
        name: 'TeamMembers',
        component: () => import('@/views/team/TeamMemberList.vue'),
        meta: { title: '团队成员', perm: 'team:member:view' }
      },
      {
        path: 'team/roles',
        redirect: '/team/members'
      },
      {
        path: 'chat',
        name: 'ChatRoom',
        component: () => import('@/views/chat/ChatRoom.vue'),
        meta: { title: '团队群聊', perm: 'team:project:view' }
      },
      {
        path: 'notices',
        name: 'NoticeCenter',
        component: () => import('@/views/notification/NoticeCenter.vue'),
        meta: { title: '通知中心' }
      },
      {
        path: 'support',
        name: 'Support',
        component: () => import('@/views/support/SupportHome.vue'),
        meta: { title: '客服工单' }
      },
      {
        path: 'billing/orders',
        name: 'TeamOrderList',
        component: () => import('@/views/billing/TeamOrderList.vue'),
        meta: { title: '订单', perm: 'team:billing:view' }
      },

      // 账号安全：从右上角用户菜单进入，不进左侧导航
      {
        path: 'settings/sessions',
        name: 'SessionManage',
        component: () => import('@/views/auth/SessionManage.vue'),
        meta: { title: '登录设备' }
      },
      {
        path: 'settings/security',
        name: 'AccountSecurity',
        component: () => import('@/views/auth/AccountSecurity.vue'),
        meta: { title: '账号安全' }
      },

      // ===== 平台侧 =====
      {
        path: 'platform/tenants',
        name: 'PlatformTenantList',
        component: () => import('@/views/platform/PlatformTenantList.vue'),
        meta: { title: '租户管理', perm: 'platform:tenant:list' }
      },
      {
        path: 'platform/orders',
        name: 'PlatformOrderList',
        component: () => import('@/views/platform/PlatformOrderList.vue'),
        meta: { title: '订单管理', perm: 'platform:order:view' }
      },
      {
        path: 'platform/admins',
        name: 'PlatformAdminList',
        component: () => import('@/views/platform/PlatformAdminList.vue'),
        meta: { title: '平台账号', perm: 'platform:admin:view' }
      },
      {
        path: 'platform/support-accounts',
        name: 'PlatformSupportAccounts',
        component: () => import('@/views/platform/PlatformAdminList.vue'),
        meta: { title: '客服账号', perm: 'platform:admin:view' }
      },
      {
        path: 'platform/roles',
        name: 'PlatformRoleList',
        component: () => import('@/views/platform/PlatformRoleList.vue'),
        meta: { title: '角色管理', perm: 'platform:role:view' }
      },
      {
        path: 'platform/permissions',
        name: 'PermissionCatalog',
        component: () => import('@/views/platform/PermissionCatalog.vue'),
        meta: { title: '权限管理', perm: 'platform:permission:view' }
      },
      {
        path: 'platform/menus',
        name: 'PlatformMenuTree',
        component: () => import('@/views/platform/PlatformMenuTree.vue'),
        meta: { title: '菜单管理', perm: 'platform:menu:view' }
      },
      {
        path: 'platform/tickets',
        name: 'PlatformTickets',
        component: () => import('@/views/platform/PlatformTicketWorkbench.vue'),
        meta: { title: '客服工单台', perm: 'platform:ticket:view' }
      },
      {
        path: 'platform/operation-logs',
        name: 'PlatformOperationLogs',
        component: () => import('@/views/platform/PlatformLogList.vue'),
        meta: { title: '操作日志', perm: 'platform:audit:view', logType: 'OPERATION' }
      },
      {
        path: 'platform/audit-logs',
        name: 'PlatformAuditLogs',
        component: () => import('@/views/platform/PlatformLogList.vue'),
        meta: { title: '审计日志', perm: 'platform:audit:view', logType: 'AUDIT' }
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: () => import('@/views/error/NotFound.vue'),
    meta: { requiresAuth: false, title: '页面不存在' }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

setupGuards(router)

export default router
