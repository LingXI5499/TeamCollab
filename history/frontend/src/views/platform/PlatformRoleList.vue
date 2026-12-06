<template>
  <div class="role-page">
    <header class="page-head">
      <div>
        <h1>角色管理</h1>
        <p class="sub">MVP 平台只保留一个可管理的客服角色；超管是内置固定身份，不进入角色列表。</p>
      </div>
      <div class="head-actions">
        <el-button :loading="loading" @click="load">刷新</el-button>
      </div>
    </header>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false">
      <template #default>
        <el-button type="primary" link @click="load">重试</el-button>
      </template>
    </el-alert>

    <section class="panel">
      <el-table v-loading="loading" :data="pagedRoles" empty-text="暂无平台角色" row-key="id">
        <el-table-column label="角色" min-width="210">
          <template #default="{ row }">
            <div class="role-name">{{ row.roleName }}</div>
            <span class="role-code">{{ row.roleCode }}</span>
          </template>
        </el-table-column>
        <el-table-column label="数据范围" width="112">
          <template #default="{ row }">{{ scopeLabel(row.dataScope) }}</template>
        </el-table-column>
        <el-table-column label="权限 / 账号" width="118">
          <template #default="{ row }">
            <span class="count"><b>{{ row.permissionCount }}</b> 权限</span>
            <span class="count"><b>{{ row.adminCount }}</b> 账号</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="118">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 1 ? 'success' : 'info'" effect="plain">
              {{ row.status === 1 ? '启用' : '停用' }}
            </el-tag>
            <el-tag v-if="isBuiltin(row)" size="small" type="warning" effect="plain" class="builtin-tag">
              内置
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="说明" min-width="230" show-overflow-tooltip>
          <template #default="{ row }">{{ row.remark || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="300" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openPermissions(row)">
              {{ isSuper(row) ? '查看权限' : '权限' }}
            </el-button>
            <el-button link type="primary" @click="openMenus(row)">
              {{ isSuper(row) ? '查看菜单' : '菜单' }}
            </el-button>
            <el-button v-if="canEdit(row)" link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="canToggle(row)" link :type="row.status === 1 ? 'warning' : 'success'" @click="toggleStatus(row)">
              {{ row.status === 1 ? '停用' : '启用' }}
            </el-button>
            <span v-if="isSuper(row)" class="locked-hint">只读</span>
          </template>
        </el-table-column>
      </el-table>

      <div v-if="roles.length" class="pager">
        <el-pagination
          v-model:current-page="rolePage"
          v-model:page-size="roleSize"
          :page-sizes="[10, 20, 50]"
          :total="roles.length"
          layout="total, sizes, prev, pager, next"
          background
        />
      </div>
    </section>

    <el-dialog v-model="roleDialog" :title="editingRoleId ? '编辑角色' : '新建角色'" width="540px">
      <el-form ref="roleFormRef" :model="roleForm" :rules="roleRules" label-width="92px">
        <el-form-item label="角色编码" prop="roleCode">
          <el-input
            v-model="roleForm.roleCode"
            :disabled="Boolean(editingRoleId)"
            placeholder="大写字母开头，如 PLATFORM_CUSTOMER"
          />
        </el-form-item>
        <el-form-item label="角色名称" prop="roleName">
          <el-input v-model="roleForm.roleName" />
        </el-form-item>
        <el-form-item label="数据范围">
          <el-select v-model="roleForm.dataScope" style="width: 100%">
            <el-option label="全部数据（平台运营）" value="ALL" />
            <el-option label="仅租户服务数据（客服）" value="TENANT_SERVICE" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="roleForm.status" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="说明">
          <el-input v-model="roleForm.remark" type="textarea" :rows="2" placeholder="这个角色负责什么" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="roleDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveRole">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="permissionDialog"
      :title="isSuper(activeRole) ? '查看超管权限' : '分配权限'"
      width="680px"
    >
      <el-alert
        v-if="isSuper(activeRole)"
        title="超级管理员权限恒等于平台全量，不可裁剪；其他角色按分组勾选。"
        type="info"
        :closable="false"
        show-icon
        class="dialog-alert"
      />
      <el-alert
        v-else-if="activeRole?.roleCode === 'PLATFORM_SUPPORT'"
        title="客服角色不能获得角色/权限/菜单维护、账号维护、利润查看与退款终审等超管独有权限。"
        type="warning"
        :closable="false"
        show-icon
        class="dialog-alert"
      />
      <div v-loading="permissionLoading" class="perm-wrap">
        <div v-for="group in permissionGroups" :key="group.name" class="perm-group">
          <div class="perm-group-head">
            <b>{{ groupLabel(group.name) }}</b>
            <el-button v-if="canAssignPermissions" link type="primary" @click="toggleGroup(group)">
              {{ group.items.every((item) => selectedPermissions.includes(item.permCode)) ? '清空' : '全选' }}
            </el-button>
          </div>
          <el-checkbox-group v-model="selectedPermissions">
            <el-checkbox
              v-for="item in group.items"
              :key="item.permCode"
              :label="item.permCode"
              :disabled="permissionDisabled(item)"
            >
              <span class="perm-name">{{ item.permName }}</span>
              <span class="perm-code">{{ item.permCode }}</span>
            </el-checkbox>
          </el-checkbox-group>
        </div>
        <el-empty v-if="!permissionLoading && permissionGroups.length === 0" description="暂无可分配权限" />
      </div>
      <template #footer>
        <el-button @click="permissionDialog = false">{{ canAssignPermissions ? '取消' : '关闭' }}</el-button>
        <el-button v-if="canAssignPermissions" type="primary" :loading="saving" @click="savePermissions">
          保存
        </el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="menuDialog" :title="isSuper(activeRole) ? '查看超管菜单' : '分配菜单'" width="560px">
      <el-alert
        v-if="isSuper(activeRole)"
        title="超级管理员默认拥有全部可见菜单，不可裁剪；其他角色按菜单树勾选。"
        type="info"
        :closable="false"
        show-icon
        class="dialog-alert"
      />
      <el-tree
        ref="menuTreeRef"
        v-loading="menuLoading"
        :data="menus"
        node-key="id"
        show-checkbox
        check-strictly
        default-expand-all
        :props="menuTreeProps"
        empty-text="暂无平台菜单"
        class="menu-tree"
      />
      <template #footer>
        <el-button @click="menuDialog = false">{{ canAssignMenus ? '取消' : '关闭' }}</el-button>
        <el-button v-if="canAssignMenus" type="primary" :loading="saving" @click="saveMenus">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { platformApi, type PermissionItem, type PlatformMenuItem, type PlatformRoleItem } from '@/api'
import { HttpError } from '@/api/http'
import { usePermissionStore } from '@/stores/permission'

interface PermissionGroup {
  name: string
  items: PermissionItem[]
}

const permissionStore = usePermissionStore()
const canManageRoles = computed(() => permissionStore.hasPerm('platform:role:manage'))
const canManageMenus = computed(() => permissionStore.hasPerm('platform:menu:manage'))

const roles = ref<PlatformRoleItem[]>([])
const loading = ref(false)
const error = ref('')
const rolePage = ref(1)
const roleSize = ref(10)
const pagedRoles = computed(() => {
  const start = (rolePage.value - 1) * roleSize.value
  return roles.value.slice(start, start + roleSize.value)
})

const roleDialog = ref(false)
const editingRoleId = ref('')
const saving = ref(false)
const roleFormRef = ref<FormInstance>()
const roleForm = reactive({
  roleCode: '',
  roleName: '',
  dataScope: 'ALL',
  status: 1,
  remark: ''
})

const roleRules: FormRules = {
  roleCode: [
    { required: true, message: '请输入角色编码', trigger: 'blur' },
    { pattern: /^[A-Z][A-Z0-9_]{2,63}$/, message: '大写字母开头，只能含大写字母、数字和下划线', trigger: 'blur' }
  ],
  roleName: [{ required: true, message: '请输入角色名称', trigger: 'blur' }]
}

const platformPermissions = ref<PermissionItem[]>([])
const permissionDialog = ref(false)
const permissionLoading = ref(false)
const selectedPermissions = ref<string[]>([])
const activeRole = ref<PlatformRoleItem>()
const permissionGroups = computed<PermissionGroup[]>(() => {
  const grouped = new Map<string, PermissionItem[]>()
  const support = activeRole.value?.roleCode === 'PLATFORM_SUPPORT'
  for (const item of platformPermissions.value) {
    if (support && !SUPPORT_ALLOWED.has(item.permCode)) continue
    const key = item.permGroup || 'other'
    if (!grouped.has(key)) grouped.set(key, [])
    grouped.get(key)?.push(item)
  }
  const order = ['rbac', 'tenant', 'billing', 'support', 'project', 'dashboard', 'audit']
  return Array.from(grouped.entries())
    .map(([name, items]) => ({ name, items }))
    .sort((a, b) => {
      const ai = order.indexOf(a.name)
      const bi = order.indexOf(b.name)
      return (ai < 0 ? 99 : ai) - (bi < 0 ? 99 : bi)
    })
})
const canAssignPermissions = computed(() => canManageRoles.value && !isSuper(activeRole.value))

const menus = ref<PlatformMenuItem[]>([])
const menuDialog = ref(false)
const menuLoading = ref(false)
const selectedMenuIds = ref<string[]>([])
const menuTreeRef = ref()
const canAssignMenus = computed(() => canManageMenus.value && !isSuper(activeRole.value))
const menuTreeProps = computed(() => ({
  label: 'menuName',
  children: 'children',
  disabled: () => !canAssignMenus.value
}))

// MVP 客服角色白名单：租户、订单、工单三组；前端只展示可分配项，后端仍会校验
const SUPPORT_ALLOWED = new Set([
  'platform:tenant:list',
  'platform:tenant:detail',
  'platform:tenant:create',
  'platform:tenant:update',
  'platform:tenant:suspend',
  'platform:order:view',
  'platform:order:manage',
  'platform:ticket:view',
  'platform:ticket:assign',
  'platform:ticket:close'
])

const GROUP_LABEL: Record<string, string> = {
  rbac: '角色与权限',
  tenant: '租户管理',
  order: '订单管理',
  billing: '商业与账单',
  support: '客服工单',
  dashboard: '运营看板',
  project: '项目模板',
  admin: '平台账号',
  audit: '审计'
}

function groupLabel(group: string) {
  return GROUP_LABEL[group] || group
}

function scopeLabel(scope?: string) {
  return scope === 'TENANT_SERVICE' ? '租户服务' : '全部数据'
}

function isSuper(role?: PlatformRoleItem) {
  return role?.roleCode === 'PLATFORM_SUPER_ADMIN'
}

function isBuiltin(role: PlatformRoleItem) {
  return role.isUnique === 1 || role.roleCode === 'PLATFORM_SUPPORT'
}

function canEdit(role: PlatformRoleItem) {
  return canManageRoles.value && !isSuper(role)
}

function canToggle(role: PlatformRoleItem) {
  return canManageRoles.value && !isSuper(role)
}

function canDelete(role: PlatformRoleItem) {
  return canManageRoles.value && !isBuiltin(role)
}

function permissionDisabled(item: PermissionItem) {
  if (!canAssignPermissions.value) return true
  // 客服角色只渲染白名单内的权限，这里不再需要逐项黑名单判断
  return item.status === 0
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    roles.value = await platformApi.roles()
    rolePage.value = 1
  } catch (e) {
    roles.value = []
    error.value = e instanceof HttpError ? e.message : '加载平台角色失败'
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingRoleId.value = ''
  Object.assign(roleForm, { roleCode: '', roleName: '', dataScope: 'ALL', status: 1, remark: '' })
  roleDialog.value = true
}

function openEdit(row: PlatformRoleItem) {
  editingRoleId.value = row.id
  Object.assign(roleForm, {
    roleCode: row.roleCode,
    roleName: row.roleName,
    dataScope: row.dataScope || 'ALL',
    status: row.status,
    remark: row.remark || ''
  })
  roleDialog.value = true
}

async function saveRole() {
  const valid = await roleFormRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    if (editingRoleId.value) {
      await platformApi.updateRole(editingRoleId.value, {
        roleName: roleForm.roleName,
        dataScope: roleForm.dataScope,
        status: roleForm.status,
        remark: roleForm.remark
      })
      ElMessage.success('角色已更新')
    } else {
      await platformApi.createRole({
        roleCode: roleForm.roleCode,
        roleName: roleForm.roleName,
        dataScope: roleForm.dataScope,
        status: roleForm.status,
        remark: roleForm.remark
      })
      ElMessage.success('角色已创建，请继续分配权限与菜单')
    }
    roleDialog.value = false
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '保存角色失败')
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: PlatformRoleItem) {
  const next = row.status === 1 ? 0 : 1
  try {
    await platformApi.patchRole(row.id, { status: next })
    ElMessage.success(next === 1 ? '角色已启用' : '角色已停用')
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '调整状态失败')
  }
}

async function remove(row: PlatformRoleItem) {
  try {
    await ElMessageBox.confirm(`确定删除角色「${row.roleName}」？删除后不可恢复。`, '删除角色', {
      type: 'warning'
    })
  } catch {
    return
  }
  try {
    await platformApi.deleteRole(row.id)
    ElMessage.success('角色已删除')
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '删除角色失败')
  }
}

async function ensurePermissions() {
  if (platformPermissions.value.length) return
  permissionLoading.value = true
  try {
    platformPermissions.value = await platformApi.permissions('PLATFORM')
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '加载权限目录失败')
  } finally {
    permissionLoading.value = false
  }
}

async function openPermissions(row: PlatformRoleItem) {
  activeRole.value = row
  await ensurePermissions()
  selectedPermissions.value = isSuper(row)
    ? platformPermissions.value.map((item) => item.permCode)
    : row.permissions.filter((code) => row.roleCode !== 'PLATFORM_SUPPORT' || SUPPORT_ALLOWED.has(code))
  permissionDialog.value = true
}

function toggleGroup(group: PermissionGroup) {
  const codes = group.items.map((item) => item.permCode)
  const allSelected = codes.every((code) => selectedPermissions.value.includes(code))
  const next = new Set(selectedPermissions.value)
  if (allSelected) {
    codes.forEach((code) => next.delete(code))
  } else {
    codes.forEach((code) => next.add(code))
  }
  selectedPermissions.value = Array.from(next)
}

async function savePermissions() {
  if (!activeRole.value) return
  saving.value = true
  try {
    await platformApi.assignRolePermissions(activeRole.value.id, selectedPermissions.value)
    ElMessage.success('权限已保存')
    permissionDialog.value = false
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '保存权限失败')
  } finally {
    saving.value = false
  }
}

async function ensureMenus() {
  if (menus.value.length) return
  menuLoading.value = true
  try {
    menus.value = await platformApi.menus()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '加载平台菜单失败')
  } finally {
    menuLoading.value = false
  }
}

function flattenMenuIds(nodes: PlatformMenuItem[]): string[] {
  return nodes.flatMap((node) => [node.id, ...flattenMenuIds(node.children || [])])
}

async function openMenus(row: PlatformRoleItem) {
  activeRole.value = row
  await ensureMenus()
  menuDialog.value = true
  await nextTick()
  const checked = isSuper(row) ? flattenMenuIds(menus.value) : row.menuIds
  menuTreeRef.value?.setCheckedKeys(checked)
}

async function saveMenus() {
  if (!activeRole.value) return
  const checked = (menuTreeRef.value?.getCheckedKeys() || []) as string[]
  saving.value = true
  try {
    await platformApi.assignRoleMenus(activeRole.value.id, checked)
    ElMessage.success('菜单已保存')
    menuDialog.value = false
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '保存菜单失败')
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.role-page {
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
.page-head h1 {
  margin: 0;
  color: var(--tc-text);
  font-size: 26px;
  font-weight: 600;
  letter-spacing: -0.02em;
}
.sub {
  margin: 7px 0 0;
  color: var(--tc-text-secondary);
  font-size: 13px;
}
.head-actions {
  display: flex;
  gap: 8px;
  padding-top: 2px;
}
.panel {
  padding: 4px 18px 16px;
  border: 1px solid var(--tc-border);
  border-radius: var(--tc-radius);
  background: var(--tc-surface);
}
.role-name {
  color: var(--tc-text);
  font-size: 13px;
  font-weight: 500;
}
.role-code {
  display: block;
  margin-top: 2px;
  color: var(--tc-text-muted);
  font-family: var(--tc-font-figure);
  font-size: 10.5px;
}
.count {
  display: block;
  color: var(--tc-text-muted);
  font-size: 11px;
}
.count + .count {
  margin-top: 2px;
}
.count b {
  color: var(--tc-text);
  font-weight: 600;
}
.builtin-tag {
  margin-left: 6px;
}
.locked-hint {
  color: var(--tc-text-muted);
  font-size: 11px;
}
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}
.dialog-alert {
  margin-bottom: 12px;
}
.perm-wrap {
  max-height: 430px;
  overflow-y: auto;
  padding-right: 4px;
}
.perm-group + .perm-group {
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px solid var(--tc-border);
}
.perm-group-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 7px;
  color: var(--tc-text-secondary);
  font-size: 12px;
}
.perm-group-head b {
  font-weight: 600;
}
.perm-name {
  margin-right: 8px;
  font-size: 12px;
}
.perm-code {
  color: var(--tc-text-muted);
  font-family: var(--tc-font-figure);
  font-size: 10px;
}
.menu-tree {
  max-height: 420px;
  overflow-y: auto;
  padding: 4px 0;
}
@media (max-width: 960px) {
  .page-head {
    flex-direction: column;
  }
}
</style>
