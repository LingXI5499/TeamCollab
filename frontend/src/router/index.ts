import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { setupGuards } from './guards'

/**
 * 路由表：按模块拆分，页面文件名必须体现作用（禁止 index.vue）。
 *
 * 加路由的约定：
 * - 业务页挂在 DefaultLayout 下，`meta.requiresAuth` 默认 true
 * - 需要权限的页写 `meta.perm`，值是后端权限码
 * - 三个开发只往自己模块的区块里加，不要改别人的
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
      // ===== 通用 =====
      {
        path: 'workbench',
        name: 'WorkbenchHome',
        component: () => import('@/views/workbench/WorkbenchHome.vue'),
        meta: { title: '工作台' }
      },

      // ===== 线 1：平台与权限 =====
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
      {
        path: 'settings/roles',
        name: 'TeamRoleAccess',
        component: () => import('@/views/team/TeamAccessControl.vue'),
        props: { tab: 'roles' },
        meta: { title: '角色权限', perm: 'team:role:view' }
      },
      {
        path: 'settings/permissions',
        name: 'TeamPermissionCatalog',
        component: () => import('@/views/team/TeamAccessControl.vue'),
        props: { tab: 'permissions' },
        meta: { title: '权限目录', perm: 'team:role:view' }
      },
      {
        path: 'settings/menus',
        name: 'TeamMenuConfig',
        component: () => import('@/views/team/TeamAccessControl.vue'),
        props: { tab: 'menus' },
        meta: { title: '菜单配置', perm: 'team:role:view' }
      },
      {
        path: 'platform/dashboard',
        name: 'PlatformDashboard',
        component: () => import('@/views/platform/PlatformDashboard.vue'),
        meta: { title: '平台看板', perm: 'platform:dashboard:view' }
      },
      {
        path: 'platform/tenants',
        name: 'PlatformTenantList',
        component: () => import('@/views/platform/PlatformTenantList.vue'),
        meta: { title: '租户管理', perm: 'platform:tenant:list' }
      },
      {
        path: 'platform/onboarding',
        name: 'PlatformOnboarding',
        component: () => import('@/views/platform/PlatformOnboarding.vue'),
        meta: { title: '开通与初始化', perm: 'platform:onboarding:view' }
      },
      {
        path: 'platform/templates',
        name: 'PlatformTemplateList',
        component: () => import('@/views/platform/PlatformTemplateList.vue'),
        meta: { title: '项目模板', perm: 'platform:template:view' }
      },
      {
        path: 'platform/permissions',
        name: 'PermissionCatalog',
        component: () => import('@/views/platform/PermissionCatalog.vue'),
        meta: { title: '权限目录', perm: 'platform:permission:view' }
      },
      {
        path: 'platform/roles',
        name: 'PlatformRoleList',
        component: () => import('@/views/platform/PlatformRoleList.vue'),
        meta: { title: '平台角色', perm: 'platform:role:view' }
      },
      {
        path: 'platform/menus',
        name: 'PlatformMenuTree',
        component: () => import('@/views/platform/PlatformMenuTree.vue'),
        meta: { title: '平台菜单', perm: 'platform:menu:view' }
      },
      {
        path: 'platform/admins',
        name: 'PlatformAdminList',
        component: () => import('@/views/platform/PlatformAdminList.vue'),
        meta: { title: '平台账号', perm: 'platform:admin:view' }
      },
      {
        path: 'platform/offboarding',
        name: 'OffboardingPanel',
        component: () => import('@/views/platform/OffboardingPanel.vue'),
        meta: { title: '租户注销' }
      },

      // ===== 线 2：交付主线 =====
      {
        path: 'team/overview',
        name: 'TeamOverview',
        component: () => import('@/views/team/TeamOverview.vue'),
        meta: { title: '团队概览', perm: 'team:workbench:view' }
      },
      {
        path: 'team/templates',
        name: 'TeamTemplateLibrary',
        component: () => import('@/views/team/TeamTemplateLibrary.vue'),
        meta: { title: '项目模板', perm: 'team:project:view' }
      },
      {
        path: 'team/settings',
        name: 'TeamSettings',
        component: () => import('@/views/team/TeamSettings.vue'),
        meta: { title: '团队设置', perm: 'team:settings:edit' }
      },
      {
        path: 'projects/create',
        name: 'ProjectCreateWizard',
        component: () => import('@/views/project/ProjectCreateWizard.vue'),
        meta: { title: '新建项目', perm: 'team:project:create' }
      },
      {
        path: 'projects/:id/roles',
        name: 'ProjectRoleConfig',
        component: () => import('@/views/project/ProjectRoleConfig.vue'),
        meta: { title: '项目角色配置', perm: ['team:role:manage', 'project:role:manage'] }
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
        // 团队域任务视图走 team:task:view；进入具体项目后再用 project:task:view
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
        meta: { title: '周 / 日计划', perm: ['project:plan:view', 'team:plan:view'] }
      },
      {
        path: 'team/members',
        name: 'TeamMembers',
        component: () => import('@/views/team/TeamMemberList.vue'),
        meta: { title: '成员与席位', perm: 'team:member:view' }
      },

      // ===== 线 3：商业与协作 =====
      {
        path: 'billing',
        name: 'Billing',
        component: () => import('@/views/billing/BillingHome.vue'),
        meta: { title: '套餐与账单', perm: 'team:billing:view' }
      },
      {
        path: 'support',
        name: 'Support',
        component: () => import('@/views/support/SupportHome.vue'),
        meta: { title: '客服工单' }
      },
      {
        path: 'chat',
        name: 'ChatRoom',
        component: () => import('@/views/chat/ChatRoom.vue'),
        meta: { title: '团队群聊', perm: 'team:project:view' }
      },
      {
        path: 'files',
        name: 'FileLibrary',
        component: () => import('@/views/file/FileLibrary.vue'),
        meta: { title: '项目文件', perm: 'project:file:view' }
      },
      {
        path: 'docs',
        name: 'DocLibrary',
        component: () => import('@/views/doc/DocLibrary.vue'),
        meta: { title: '协作文档', perm: 'project:doc:view' }
      },
      {
        path: 'notices',
        name: 'NoticeCenter',
        component: () => import('@/views/notification/NoticeCenter.vue'),
        meta: { title: '通知中心' }
      },

      // ===== 线 3：平台运营（仅平台账号可见） =====
      {
        path: 'platform/refunds',
        name: 'PlatformRefundWorkbench',
        component: () => import('@/views/platform/RefundWorkbench.vue'),
        meta: { title: '退款工作台', perm: 'platform:order:view' }
      },
      {
        path: 'platform/plans',
        name: 'PlatformPlans',
        component: () => import('@/views/platform/PlansManage.vue'),
        meta: { title: '套餐与价格', perm: 'platform:plan:view' }
      },
      {
        path: 'platform/orders',
        name: 'PlatformOrders',
        component: () => import('@/views/platform/OrdersManage.vue'),
        meta: { title: '订单运营', perm: 'platform:order:view' }
      },
      {
        path: 'platform/invoices',
        name: 'PlatformInvoices',
        component: () => import('@/views/platform/InvoicesManage.vue'),
        meta: { title: '发票管理', perm: 'platform:finance:invoice:view' }
      },
      {
        path: 'platform/reconcile',
        name: 'PlatformReconcile',
        component: () => import('@/views/platform/ReconcileWorkbench.vue'),
        meta: { title: '对账', perm: 'platform:order:view' }
      },
      {
        path: 'platform/dunning',
        name: 'PlatformDunning',
        component: () => import('@/views/platform/DunningBoard.vue'),
        meta: { title: '催收看板', perm: 'platform:order:view' }
      },
      {
        path: 'platform/tickets',
        name: 'PlatformTickets',
        component: () => import('@/views/platform/PlatformTicketWorkbench.vue'),
        meta: { title: '客服工单台', perm: 'platform:ticket:view' }
      },
      {
        path: 'platform/audit',
        name: 'PlatformAuditLogList',
        component: () => import('@/views/audit/AuditLogList.vue'),
        // 同一个组件两种数据范围：props 决定调租户接口还是平台接口
        props: { platform: true },
        meta: { title: '平台审计', perm: 'platform:audit:view' }
      },

      // ===== 线 3：审计与导出（租户） =====
      {
        path: 'audit',
        name: 'AuditLogList',
        component: () => import('@/views/audit/AuditLogList.vue'),
        props: { platform: false },
        meta: { title: '团队审计', perm: 'team:audit:view' }
      },
      {
        path: 'exports',
        name: 'ExportCenter',
        component: () => import('@/views/export/ExportCenter.vue'),
        meta: { title: '导出中心', perm: 'team:audit:view' }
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
