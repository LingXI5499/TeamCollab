import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/login' },
    {
      path: '/login',
      component: () => import('@/views/Login.vue'),
      meta: { public: true }
    },
    {
      path: '/register',
      component: () => import('@/views/Register.vue'),
      meta: { public: true }
    },
    {
      path: '/platform',
      component: () => import('@/layouts/PlatformLayout.vue'),
      meta: { platform: true },
      redirect: '/platform/dashboard',
      children: [
        { path: 'dashboard', component: () => import('@/views/platform/Dashboard.vue') },
        { path: 'tenants', component: () => import('@/views/platform/Tenants.vue') },
        { path: 'packages', component: () => import('@/views/platform/Packages.vue') },
        { path: 'orders', component: () => import('@/views/platform/Orders.vue') },
        { path: 'refunds', component: () => import('@/views/platform/Refunds.vue') }
      ]
    },
    {
      path: '/app',
      component: () => import('@/layouts/TenantLayout.vue'),
      meta: { tenant: true },
      redirect: '/app/dashboard',
      children: [
        { path: 'dashboard', component: () => import('@/views/tenant/Dashboard.vue') },
        { path: 'projects', component: () => import('@/views/tenant/Projects.vue') },
        { path: 'projects/:id', component: () => import('@/views/tenant/ProjectDetail.vue') },
        { path: 'tasks', component: () => import('@/views/tenant/Tasks.vue') },
        { path: 'kanban', component: () => import('@/views/tenant/Kanban.vue') },
        { path: 'chat', component: () => import('@/views/tenant/Chat.vue') },
        { path: 'files', component: () => import('@/views/tenant/Files.vue') },
        { path: 'stats', component: () => import('@/views/tenant/Stats.vue') },
        { path: 'members', component: () => import('@/views/tenant/Members.vue') },
        { path: 'org', component: () => import('@/views/tenant/Org.vue') },
        { path: 'dict', component: () => import('@/views/tenant/Dict.vue') },
        { path: 'billing', component: () => import('@/views/tenant/Billing.vue') },
        { path: 'profile', component: () => import('@/views/tenant/Profile.vue') }
      ]
    }
  ]
})

router.beforeEach((to) => {
  const auth = useAuthStore()
  if (to.meta.public) {
    if (auth.isLoggedIn) {
      return auth.isPlatform ? '/platform/dashboard' : '/app/dashboard'
    }
    return true
  }
  if (!auth.isLoggedIn) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (to.meta.platform && !auth.isPlatform) {
    return '/app/dashboard'
  }
  if (to.meta.tenant && !auth.isTenant) {
    return '/platform/dashboard'
  }
  return true
})

export default router
