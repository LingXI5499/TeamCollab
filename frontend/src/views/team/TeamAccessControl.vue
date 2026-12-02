<template>
  <div class="access-page">
    <header class="page-head">
      <div>
        <p class="eyebrow">TEAM / ACCESS</p>
        <h1>角色、权限与菜单</h1>
        <p class="sub">
          团队身份只有组长、团队管理员、团队成员三种。角色决定能做什么，菜单决定在侧栏看到什么；
          观察员属于项目角色，不在这里配置。
        </p>
      </div>
      <div class="head-actions">
        <el-button @click="loadAll">刷新</el-button>
      </div>
    </header>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false">
      <template #default>
        <el-button size="small" @click="loadAll">重试</el-button>
      </template>
    </el-alert>

    <el-tabs v-model="activeTab" class="access-tabs">
      <!-- ==================== 团队角色 ==================== -->
      <el-tab-pane label="团队角色" name="roles">
        <div class="role-layout">
          <aside class="role-list">
            <button
              v-for="role in roles"
              :key="role.id"
              type="button"
              class="role-card"
              :class="{ active: role.id === selectedRoleId }"
              @click="selectRole(role)"
            >
              <div class="role-top">
                <b>{{ role.roleName }}</b>
                <el-tag v-if="role.roleCode === 'TENANT_OWNER'" size="small" type="danger" effect="plain">唯一</el-tag>
              </div>
              <p>{{ role.remark || roleHint(role.roleCode) }}</p>
              <div class="role-meta">
                <span>{{ role.memberCount }} 人</span>
                <span>{{ role.permissionCount }} 项权限</span>
              </div>
            </button>
          </aside>

          <section class="role-detail">
            <div class="detail-head">
              <div>
                <h2>{{ activeRole?.roleName }}</h2>
                <p>{{ activeRole ? roleHint(activeRole.roleCode) : '' }}</p>
              </div>
              <el-button
                v-if="canManagePermissions && activeRole && activeRole.roleCode !== 'TENANT_OWNER'"
                type="primary"
                :loading="saving"
                @click="savePermissions"
              >
                保存权限
              </el-button>
              <span v-else-if="activeRole?.roleCode === 'TENANT_OWNER'" class="readonly">最高权限，只读</span>
            </div>

            <el-alert
              v-if="activeRole?.roleCode === 'TENANT_OWNER'"
              type="info"
              :closable="false"
              class="owner-tip"
              title="组长权限恒为团队全量：可以查看，不能在页面上裁剪，避免把自己锁在门外。"
            />

            <div v-loading="loading" class="perm-groups">
              <div v-for="group in permissionGroups" :key="group.name" class="perm-group">
                <div class="group-head">
                  <b>{{ groupLabel(group.name) }}</b>
                  <span>{{ group.items.length }} 项</span>
                </div>
                <el-checkbox-group
                  v-model="selectedPermissions"
                  :disabled="!canManagePermissions || activeRole?.roleCode === 'TENANT_OWNER'"
                  class="perm-checks"
                >
                  <el-checkbox v-for="item in group.items" :key="item.permCode" :label="item.permCode">
                    <span class="perm-name">{{ item.permName }}</span>
                    <code class="perm-code">{{ item.permCode }}</code>
                  </el-checkbox>
                </el-checkbox-group>
              </div>
            </div>
          </section>
        </div>
      </el-tab-pane>

      <!-- ==================== 权限目录 ==================== -->
      <el-tab-pane label="权限目录" name="permissions">
        <section class="catalog">
          <div class="catalog-head">
            <div>
              <h2>团队域权限目录</h2>
              <p>共 {{ permissions.length }} 项；权限码与后端 <code>@RequirePerm</code> 一一对应，不能在前端伪造。</p>
            </div>
            <el-input v-model="permKeyword" placeholder="搜索权限名称或编码" clearable class="catalog-search" />
          </div>
          <el-table :data="filteredPermissions" v-loading="loading" row-key="permCode" class="table">
            <el-table-column prop="permName" label="权限名称" min-width="150" />
            <el-table-column prop="permCode" label="权限码" min-width="210">
              <template #default="{ row }"><code>{{ row.permCode }}</code></template>
            </el-table-column>
            <el-table-column label="类型" width="90">
              <template #default="{ row }">
                <el-tag size="small" effect="plain">{{ row.permType === 'MENU' ? '菜单' : '按钮' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="分组" width="110">
              <template #default="{ row }">{{ groupLabel(row.permGroup) }}</template>
            </el-table-column>
            <el-table-column label="已授予角色" min-width="220">
              <template #default="{ row }">
                <div class="role-tags">
                  <el-tag v-for="role in rolesOfPermission(row.permCode)" :key="role.id" size="small" effect="plain">
                    {{ role.roleName }}
                  </el-tag>
                  <span v-if="rolesOfPermission(row.permCode).length === 0" class="muted">未授予</span>
                </div>
              </template>
            </el-table-column>
          </el-table>
        </section>
      </el-tab-pane>

      <!-- ==================== 菜单配置 ==================== -->
      <el-tab-pane label="菜单配置" name="menus">
        <div class="menu-layout">
          <section class="menu-panel">
            <div class="catalog-head">
              <div>
                <h2>侧栏菜单可见性</h2>
                <p>勾选后，该团队角色登录会在侧栏看到对应入口；页面内按钮仍由权限码单独控制。</p>
              </div>
              <el-select v-model="selectedRoleId" class="menu-role" @change="syncMenuRole">
                <el-option v-for="role in roles" :key="role.id" :label="role.roleName" :value="role.id" />
              </el-select>
            </div>
            <el-tree
              ref="menuTreeRef"
              v-loading="loading"
              :data="menuTree"
              node-key="id"
              show-checkbox
              check-strictly
              default-expand-all
              :props="{ label: 'menuName', children: 'children' }"
              empty-text="暂无团队菜单"
              class="menu-tree"
            />
            <div class="menu-actions">
              <span class="muted">当前：{{ activeRole?.roleName }}</span>
              <el-button
                v-if="canManageMenus && activeRole && activeRole.roleCode !== 'TENANT_OWNER'"
                type="primary"
                :loading="saving"
                @click="saveMenus"
              >
                保存菜单
              </el-button>
              <span v-else class="readonly">只读</span>
            </div>
          </section>

          <aside class="menu-note">
            <h3>菜单与权限的区别</h3>
            <p>菜单只影响“看不看得见入口”，不构成安全边界。直接调接口时，后端仍按权限码校验。</p>
            <h3>当前菜单清单</h3>
            <ul>
              <li v-for="item in flatMenus" :key="item.id">
                <b>{{ item.menuName }}</b>
                <code>{{ item.routePath }}</code>
                <span v-if="item.visible === 0" class="muted">默认隐藏</span>
              </li>
            </ul>
          </aside>
        </div>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import {
  tenantRbacApi,
  type PermissionItem,
  type TenantMenuItem,
  type TenantRoleItem
} from '@/api'
import { HttpError } from '@/api/http'
import { usePermissionStore } from '@/stores/permission'

/**
 * 团队角色权限菜单：一个页面三个视图，侧栏三个入口共用。
 * 角色权限来自 /api/tenant/roles，菜单来自 /api/tenant/menus，权限目录来自 /api/tenant/permissions。
 * 组长只读，团队管理员可改 ADMIN/MEMBER 的权限；菜单管理只对 owner 开放。
 */
const props = withDefaults(defineProps<{ tab?: string }>(), { tab: 'roles' })

const perm = usePermissionStore()
const canManagePermissions = computed(() => perm.hasPerm('team:role:manage'))
const canManageMenus = computed(() => perm.hasPerm('team:menu:manage'))

const activeTab = ref(props.tab)
const loading = ref(true)
const saving = ref(false)
const error = ref('')
const roles = ref<TenantRoleItem[]>([])
const permissions = ref<PermissionItem[]>([])
const menuTree = ref<TenantMenuItem[]>([])
const selectedRoleId = ref('')
const selectedPermissions = ref<string[]>([])
const menuTreeRef = ref()
const permKeyword = ref('')

const activeRole = computed(() => roles.value.find((role) => role.id === selectedRoleId.value))

const permissionGroups = computed(() => {
  const grouped = new Map<string, PermissionItem[]>()
  for (const item of permissions.value) {
    const key = item.permGroup || 'other'
    if (!grouped.has(key)) grouped.set(key, [])
    grouped.get(key)?.push(item)
  }
  return Array.from(grouped.entries()).map(([name, items]) => ({ name, items }))
})

const filteredPermissions = computed(() => {
  const text = permKeyword.value.trim().toLowerCase()
  if (!text) return permissions.value
  return permissions.value.filter(
    (item) =>
      item.permName.toLowerCase().includes(text) ||
      item.permCode.toLowerCase().includes(text)
  )
})

const flatMenus = computed(() => {
  const result: TenantMenuItem[] = []
  const walk = (nodes: TenantMenuItem[]) => {
    nodes.forEach((node) => {
      result.push(node)
      if (node.children?.length) walk(node.children)
    })
  }
  walk(menuTree.value)
  return result
})

const GROUP_LABEL: Record<string, string> = {
  workbench: '工作台',
  project: '项目',
  member: '成员与席位',
  rbac: '角色与权限',
  settings: '团队设置',
  billing: '账单与套餐',
  audit: '审计',
  notification: '通知',
  chat: '群聊',
  support: '客服工单',
  task: '任务',
  plan: '计划',
  team: '团队成员',
  export: '导出',
  owner: '所有者'
}

function groupLabel(group: string) {
  return GROUP_LABEL[group] || group
}

function roleHint(code: string) {
  const hints: Record<string, string> = {
    TENANT_OWNER: '团队唯一最高权限，负责组长转让、解散团队与最终裁决。',
    TENANT_ADMIN: '日常管理团队：成员、项目、角色、账单与审计，不能转让或解散团队。',
    TENANT_MEMBER: '参与项目交付：看项目、做任务、写计划、发群聊，不管理团队。'
  }
  return hints[code] || '团队内置身份'
}

function rolesOfPermission(permCode: string) {
  return roles.value.filter((role) => role.permissions.includes(permCode))
}

function selectRole(role: TenantRoleItem) {
  selectedRoleId.value = role.id
  selectedPermissions.value = [...role.permissions]
  void nextTick(() => menuTreeRef.value?.setCheckedKeys(role.menuIds))
}

function syncMenuRole() {
  const role = activeRole.value
  if (!role) return
  selectedPermissions.value = [...role.permissions]
  void nextTick(() => menuTreeRef.value?.setCheckedKeys(role.menuIds))
}

async function loadAll() {
  loading.value = true
  error.value = ''
  try {
    const [roleList, permissionList, menus] = await Promise.all([
      tenantRbacApi.roles(),
      tenantRbacApi.permissions(),
      tenantRbacApi.menus()
    ])
    roles.value = roleList
    permissions.value = permissionList
    menuTree.value = menus
    if (!selectedRoleId.value && roles.value.length) {
      selectRole(roles.value[0])
    } else {
      // 刷新后保留当前角色，但用最新授权覆盖勾选
      const current = roles.value.find((role) => role.id === selectedRoleId.value)
      if (current) selectRole(current)
    }
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '权限配置加载失败'
  } finally {
    loading.value = false
  }
}

async function savePermissions() {
  const role = activeRole.value
  if (!role) return
  saving.value = true
  try {
    await tenantRbacApi.assignRolePermissions(role.id, selectedPermissions.value)
    ElMessage.success('权限已保存，相关成员下次请求即生效')
    await loadAll()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '保存权限失败')
  } finally {
    saving.value = false
  }
}

async function saveMenus() {
  const role = activeRole.value
  if (!role) return
  const checked = (menuTreeRef.value?.getCheckedKeys() || []) as string[]
  saving.value = true
  try {
    await tenantRbacApi.assignRoleMenus(role.id, checked)
    ElMessage.success('菜单已保存')
    await loadAll()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '保存菜单失败')
  } finally {
    saving.value = false
  }
}

watch(
  () => props.tab,
  (tab) => {
    activeTab.value = tab
  }
)

onMounted(loadAll)
</script>

<style scoped>
.access-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
}
.eyebrow {
  margin: 0 0 6px;
  color: var(--tc-text-muted);
  font-size: 10px;
  letter-spacing: 0.14em;
}
.page-head h1 {
  margin: 0;
  font-size: 24px;
  font-weight: 600;
}
.sub {
  max-width: 760px;
  margin: 6px 0 0;
  color: var(--tc-text-secondary);
  font-size: 12px;
  line-height: 1.7;
}
.head-actions {
  display: flex;
  gap: 8px;
}
.access-tabs {
  min-height: 520px;
}
.role-layout {
  display: grid;
  grid-template-columns: 260px 1fr;
  gap: 16px;
}
.role-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.role-card {
  padding: 14px;
  border: 1px solid var(--tc-border);
  border-radius: 8px;
  background: var(--tc-surface);
  color: var(--tc-text);
  text-align: left;
  cursor: pointer;
  transition: border-color 150ms ease, background-color 150ms ease;
}
.role-card:hover {
  border-color: var(--tc-border-strong);
}
.role-card.active {
  border-color: var(--tc-accent);
  background: var(--tc-primary-soft);
}
.role-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.role-top b {
  font-size: 13px;
  font-weight: 600;
}
.role-card p {
  display: -webkit-box;
  overflow: hidden;
  margin: 6px 0 10px;
  color: var(--tc-text-secondary);
  font-size: 11px;
  line-height: 1.55;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}
.role-meta {
  display: flex;
  gap: 12px;
  color: var(--tc-text-muted);
  font-size: 11px;
}
.role-detail {
  padding: 16px;
  border: 1px solid var(--tc-border);
  border-radius: 8px;
  background: var(--tc-surface);
}
.detail-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--tc-border);
}
.detail-head h2 {
  margin: 0;
  font-size: 16px;
}
.detail-head p {
  margin: 5px 0 0;
  color: var(--tc-text-muted);
  font-size: 11px;
}
.owner-tip {
  margin-top: 12px;
}
.perm-groups {
  max-height: 520px;
  overflow-y: auto;
  padding-top: 12px;
}
.perm-group + .perm-group {
  margin-top: 16px;
}
.group-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 6px;
  color: var(--tc-text-secondary);
  font-size: 12px;
}
.group-head b {
  font-weight: 600;
}
.perm-checks {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 2px 14px;
}
.perm-name {
  margin-right: 6px;
  font-size: 12px;
}
.perm-code {
  color: var(--tc-text-muted);
  font-size: 10px;
}
.catalog {
  padding: 16px;
  border: 1px solid var(--tc-border);
  border-radius: 8px;
  background: var(--tc-surface);
}
.catalog-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 12px;
}
.catalog-head h2 {
  margin: 0;
  font-size: 16px;
}
.catalog-head p {
  margin: 5px 0 0;
  color: var(--tc-text-muted);
  font-size: 11px;
}
.catalog-search {
  max-width: 240px;
}
.table {
  border: 1px solid var(--tc-border);
  border-radius: 8px;
}
.role-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}
.menu-layout {
  display: grid;
  grid-template-columns: 1fr 300px;
  gap: 16px;
}
.menu-panel {
  padding: 16px;
  border: 1px solid var(--tc-border);
  border-radius: 8px;
  background: var(--tc-surface);
}
.menu-role {
  width: 170px;
}
.menu-tree {
  max-height: 460px;
  overflow-y: auto;
  padding: 8px 0;
}
.menu-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-top: 12px;
  border-top: 1px solid var(--tc-border);
}
.menu-note {
  padding: 16px;
  border: 1px solid var(--tc-border);
  border-radius: 8px;
  background: var(--tc-surface-2);
}
.menu-note h3 {
  margin: 0 0 6px;
  font-size: 12px;
}
.menu-note p {
  margin: 0 0 14px;
  color: var(--tc-text-secondary);
  font-size: 11px;
  line-height: 1.7;
}
.menu-note ul {
  margin: 0;
  padding-left: 16px;
}
.menu-note li {
  margin-bottom: 5px;
  color: var(--tc-text-secondary);
  font-size: 11px;
}
.menu-note code {
  margin-left: 6px;
  color: var(--tc-text-muted);
  font-size: 10px;
}
.muted {
  color: var(--tc-text-muted);
  font-size: 11px;
}
.readonly {
  color: var(--tc-text-muted);
  font-size: 12px;
}
@media (max-width: 1100px) {
  .role-layout,
  .menu-layout {
    grid-template-columns: 1fr;
  }
}
</style>
