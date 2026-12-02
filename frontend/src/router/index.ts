import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { setupGuards } from './guards'

/**
 * 路由表：只保留核心交付闭环。
 *
 * 团队：工作台 / 项目 / 任务 / 计划 / 群聊 / 成员 / 通知 / 客服
 * 平台：租户 / 平台账号 / 工单
 *
 * 项目模板、自定义角色/权限/菜单、账单、文件、文档、审计、导出已下线，
 * 不要在路由表里重新加回来。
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
    name: 'Register',
    component: () => import('@/views/auth/RegisterPage.vue'),
    meta: { requiresAuth: false, title: '注册' }
  },
  {
    path: '/403',
    name: 'Forbidden',
    component: () => import('@/views/error/Forbidden.vue'),
    meta: { title: '无权限' }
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
        path: 'tasks',
        name: 'ProjectTaskBoard',
        component: () => import('@/views/task/ProjectTaskBoard.vue'),
        meta: { title: '任务看板', perm: ['project:task:view', 'team:task:view'] }
      },
      {
        path: 'tasks/mine',
        name: 'TaskBoard',
        component: () => import('@/views/task/TaskBoard.vue'),
        meta: { title: '我的任务', perm: ['project:task:view', 'team:task:view'] }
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
        path: 'platform/admins',
        name: 'PlatformAdminList',
        component: () => import('@/views/platform/PlatformAdminList.vue'),
        meta: { title: '平台账号', perm: 'platform:admin:view' }
      },
      {
        path: 'platform/tickets',
        name: 'PlatformTickets',
        component: () => import('@/views/platform/PlatformTicketWorkbench.vue'),
        meta: { title: '客服工单台', perm: 'platform:ticket:view' }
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
