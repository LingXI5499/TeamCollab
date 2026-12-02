import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { authApi, meApi } from '@/api'
import { tokenStore } from '@/api/http'
import { usePermissionStore } from '@/stores/permission'
import type { CurrentUser, TeamBrief, LoginPayload } from '@/types/api'

/**
 * 登录态唯一来源。
 *
 * 规则：
 * - token 只存在这里 + localStorage，页面不要自己读写 localStorage
 * - 切团队要重载权限（权限按租户隔离，不跨租户继承）
 * - logout 必须清理权限 store，否则换账号后还残留上一个人的权限
 */
export const useUserStore = defineStore('user', () => {
  const accessToken = ref(tokenStore.getAccess())
  const user = ref<CurrentUser | null>(null)
  const teams = ref<TeamBrief[]>([])
  const currentTenantId = ref(tokenStore.getTenant())

  const isLoggedIn = computed(() => !!accessToken.value)
  const displayName = computed(() => user.value?.name || '未登录')
  const teamRole = computed(() => user.value?.teamRole || '')

  /** 登录：成功后写入 token 与团队，并选定默认团队 */
  async function login(payload: LoginPayload) {
    const permissionStore = usePermissionStore()
    // 防止从其他角色退出后残留旧权限，平台账号也必须重新装载平台菜单。
    permissionStore.reset()
    // 换账号必须丢弃上一个人的项目上下文，避免项目级 403
    tokenStore.clearProject()
    const result = await authApi.login(payload)
    tokenStore.save(result.accessToken, result.refreshToken)
    accessToken.value = result.accessToken

    teams.value = result.teams || []
    const preferred = tokenStore.getTenant()
    const fallback = teams.value[0]?.tenantId
    const tenantId = preferred && teams.value.some((t) => t.tenantId === preferred)
      ? preferred
      : fallback

    if (tenantId) {
      await switchTenant(tenantId)
    } else {
      await permissionStore.load()
    }
    await fetchProfile()
    return result
  }

  /** 切换团队：换租户头后必须重载权限 */
  async function switchTenant(tenantId: string) {
    currentTenantId.value = tenantId
    tokenStore.saveTenant(tenantId)
    await usePermissionStore().load()
  }

  async function fetchProfile() {
    user.value = await meApi.profile()
  }

  async function fetchTeams() {
    teams.value = await meApi.teams()
    return teams.value
  }

  /** 登出：服务端销毁会话，客户端无论成败都清本地 */
  async function logout() {
    try {
      await authApi.logout()
    } catch {
      // 网络失败也要清本地，否则用户卡在登录态里
    } finally {
      reset()
    }
  }

  /** 只清本地（token 失效时用） */
  function reset() {
    tokenStore.clear()
    accessToken.value = ''
    user.value = null
    teams.value = []
    currentTenantId.value = ''
    usePermissionStore().reset()
  }

  return {
    accessToken,
    user,
    teams,
    currentTenantId,
    isLoggedIn,
    displayName,
    teamRole,
    login,
    logout,
    reset,
    switchTenant,
    fetchProfile,
    fetchTeams
  }
})
