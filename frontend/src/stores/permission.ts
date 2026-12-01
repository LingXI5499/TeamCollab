import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { meApi } from '@/api'
import type { MenuNode } from '@/types/api'

/**
 * 权限与菜单。
 *
 * 三个来源要分清：
 * - permissions：权限码集合，按钮级 v-perm 用它
 * - menus：可见菜单树，侧栏用它渲染
 * - rbacVersion：权限版本号，变了说明角色被调整过，要重载
 *
 * **前端隐藏不等于有权限**：v-perm 只是体验，接口永远按权限码在服务端校验。
 */
export const usePermissionStore = defineStore('permission', () => {
  const permissions = ref<Set<string>>(new Set())
  const menus = ref<MenuNode[]>([])
  const rbacVersion = ref(0)
  const dataScope = ref<string>('SELF')
  const loaded = ref(false)

  const permissionCount = computed(() => permissions.value.size)

  /** 是否拥有某权限码；支持传数组表示"任一即可" */
  function hasPerm(code: string | string[]): boolean {
    if (!code || (Array.isArray(code) && code.length === 0)) return true
    const list = Array.isArray(code) ? code : [code]
    return list.some((c) => permissions.value.has(c))
  }

  /** 是否拥有全部权限码 */
  function hasAllPerm(codes: string[]): boolean {
    if (!codes.length) return true
    return codes.every((c) => permissions.value.has(c))
  }

  async function load(projectId?: string) {
    const [permSet, menuTree] = await Promise.all([
      meApi.permissions(projectId),
      meApi.menus(projectId)
    ])
    permissions.value = new Set(permSet.permissions || [])
    menus.value = menuTree || []
    rbacVersion.value = permSet.rbacVersion || 0
    dataScope.value = permSet.dataScope || 'SELF'
    loaded.value = true
  }

  /**
   * 判断是否需要重载。切团队、角色被调整后调用。
   * 后端 rbacVersion 变了就重载，避免用过期权限渲染页面。
   */
  async function reloadIfStale(projectId?: string) {
    const latest = await meApi.permissions(projectId)
    if (!loaded.value || latest.rbacVersion !== rbacVersion.value) {
      await load(projectId)
    }
  }

  function reset() {
    permissions.value = new Set()
    menus.value = []
    rbacVersion.value = 0
    dataScope.value = 'SELF'
    loaded.value = false
  }

  return {
    permissions,
    menus,
    rbacVersion,
    dataScope,
    loaded,
    permissionCount,
    hasPerm,
    hasAllPerm,
    load,
    reloadIfStale,
    reset
  }
})
