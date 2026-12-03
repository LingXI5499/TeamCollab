import type { Router } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { usePermissionStore } from '@/stores/permission'
import type { MenuNode } from '@/types/api'

/**
 * 路由守卫：登录态与权限的统一入口。
 *
 * 四条规则：
 * 1. 未登录访问受保护页 → 跳 /login 并带上 redirect，登录后回原页
 * 2. 已登录访问 /login → 回到该身份的首屏（团队回工作台，平台回第一个平台菜单）
 * 3. 路由带 meta.perm 且无权限 → 跳 /403（不是静默不跳，用户会以为是 bug）
 * 4. 平台账号误入工作台 → 直接送回平台首屏，不弹"需要团队成员身份"
 *
 * 注意：这里只拦"页面级"权限。按钮级用 v-perm，接口级由后端兜底。
 */
export function setupGuards(router: Router) {
  router.beforeEach(async (to) => {
    const userStore = useUserStore()
    const permStore = usePermissionStore()

    const requiresAuth = to.meta.requiresAuth !== false
    const isLoginPage = to.name === 'Login'

    /** 平台账号没有团队身份，首屏取它可见的第一个平台菜单 */
    function landingPath() {
      if (userStore.user?.principalType !== 'PLATFORM_ADMIN') return '/workbench'
      const flat: string[] = []
      const walk = (nodes: MenuNode[]) => {
        nodes.forEach((node) => {
          if (node.path && node.visible !== false) flat.push(node.path)
          if (node.children?.length) walk(node.children)
        })
      }
      walk(permStore.menus || [])
      const first = flat.find((path) => path.startsWith('/platform'))
      return first || '/platform/dashboard'
    }

    async function ensureProfile() {
      if (permStore.loaded && userStore.user) return true
      try {
        await permStore.load()
        await userStore.fetchProfile()
        return true
      } catch {
        userStore.reset()
        permStore.reset()
        return false
      }
    }

    if (!requiresAuth) {
      // 登录页：已登录就别再进来，按身份回到各自首屏
      if (isLoginPage && userStore.isLoggedIn) {
        if (!(await ensureProfile())) return true
        return { path: landingPath() }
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
    if (!(await ensureProfile())) {
      return { name: 'Login', query: { redirect: to.fullPath } }
    }

    // 平台账号进工作台没有团队上下文，直接回平台首屏
    if (to.path === '/workbench' && userStore.user?.principalType === 'PLATFORM_ADMIN') {
      return { path: landingPath() }
    }

    // 未充值/已过期/被停用：BOSS 去订单页处理，成员只看提示页
    const access = userStore.user?.tenantAccess
    if (userStore.user?.principalType !== 'PLATFORM_ADMIN'
        && access && access.canUse === false) {
      const isOwner = userStore.teamRole === 'OWNER' || userStore.teamRole === 'TENANT_OWNER'
      const allowed = to.path === '/billing/orders'
        || to.path === '/tenant-blocked'
        || to.path.startsWith('/settings')
      if (!allowed) {
        return isOwner ? { path: '/billing/orders' } : { path: '/tenant-blocked' }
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
