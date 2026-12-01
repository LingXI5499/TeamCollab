import type { Router } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { usePermissionStore } from '@/stores/permission'

/**
 * 路由守卫：登录态与权限的统一入口。
 *
 * 三条规则：
 * 1. 未登录访问受保护页 → 跳 /login 并带上 redirect，登录后回原页
 * 2. 已登录访问 /login → 直接进工作台（避免用户回退又看到登录页）
 * 3. 路由带 meta.perm 且无权限 → 跳 /403（不是静默不跳，用户会以为是 bug）
 *
 * 注意：这里只拦"页面级"权限。按钮级用 v-perm，接口级由后端兜底。
 */
export function setupGuards(router: Router) {
  router.beforeEach(async (to) => {
    const userStore = useUserStore()
    const permStore = usePermissionStore()

    const requiresAuth = to.meta.requiresAuth !== false
    const isLoginPage = to.name === 'Login'

    if (!requiresAuth) {
      // 登录页：已登录就别再进来
      if (isLoginPage && userStore.isLoggedIn) {
        return { path: '/workbench' }
      }
      return true
    }

    if (!userStore.isLoggedIn) {
      return {
        name: 'Login',
        query: { redirect: to.fullPath }
      }
    }

    // 首次进入或切团队后，权限还没装载
    if (!permStore.loaded) {
      try {
        await permStore.load()
        await userStore.fetchProfile()
      } catch {
        // 权限装载失败通常是 token 失效，让用户重新登录
        userStore.reset()
        permStore.reset()
        return { name: 'Login', query: { redirect: to.fullPath } }
      }
    }

    const required = to.meta.perm as string | string[] | undefined
    if (required && !permStore.hasPerm(required)) {
      return { name: 'Forbidden' }
    }

    return true
  })

  // 页面标题：让浏览器标签能看出在哪
  router.afterEach((to) => {
    const title = (to.meta.title as string) || ''
    document.title = title ? `${title} · TeamCollab` : 'TeamCollab'
  })
}
