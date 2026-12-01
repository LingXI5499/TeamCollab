<template>
  <div class="role-page">
    <header class="page-head">
      <div>
        <h2>平台角色</h2>
        <p>管理平台超管与客服角色；超管权限恒等于平台全量，只能通过账号页转让。</p>
      </div>
      <div class="head-actions">
        <el-button @click="load">刷新</el-button>
        <el-button v-if="canManage" type="primary" @click="openCreate">新建角色</el-button>
      </div>
    </header>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false">
      <template #default>
        <el-button type="primary" link @click="load">重试</el-button>
      </template>
    </el-alert>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="roles" empty-text="暂无平台角色" row-key="id">
        <el-table-column prop="roleCode" label="角色编码" min-width="190" show-overflow-tooltip />
        <el-table-column prop="roleName" label="角色名称" min-width="130" />
        <el-table-column label="数据范围" width="120">
          <template #default="{ row }">{{ row.dataScope }}</template>
        </el-table-column>
        <el-table-column prop="permissionCount" label="权限数" width="90" />
        <el-table-column prop="adminCount" label="账号数" width="90" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 1 ? 'success' : 'info'" effect="plain">
              {{ row.status === 1 ? '启用' : '停用' }}
            </el-tag>
            <el-tag v-if="row.isUnique === 1" size="small" type="warning" effect="plain" class="builtin-tag">
              内置
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="canManage" label="操作" width="300" fixed="right">
          <template #default="{ row }">
            <template v-if="row.isUnique !== 1">
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button link type="primary" @click="openPermissions(row)">权限</el-button>
              <el-button link type="primary" @click="openMenus(row)">菜单</el-button>
              <el-button link :type="row.status === 1 ? 'warning' : 'success'" @click="toggleStatus(row)">
                {{ row.status === 1 ? '停用' : '启用' }}
              </el-button>
              <el-button link type="danger" @click="remove(row)">删除</el-button>
            </template>
            <span v-else class="locked-hint">权限只读</span>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="roleDialog" :title="editingRoleId ? '编辑角色' : '新建角色'" width="520px">
      <el-form ref="roleFormRef" :model="roleForm" :rules="roleRules" label-width="92px">
        <el-form-item label="角色编码" prop="roleCode">
          <el-input v-model="roleForm.roleCode" :disabled="Boolean(editingRoleId)" placeholder="大写字母开头，如 PLATFORM_CUSTOMER" />
        </el-form-item>
        <el-form-item label="角色名称" prop="roleName">
          <el-input v-model="roleForm.roleName" />
        </el-form-item>
        <el-form-item label="数据范围">
          <el-select v-model="roleForm.dataScope" style="width: 100%">
            <el-option label="全部" value="ALL" />
            <el-option label="租户服务" value="TENANT_SERVICE" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="roleForm.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="roleDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveRole">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="permissionDialog" title="分配权限" width="640px">
      <div v-loading="permissionLoading" class="perm-wrap">
        <div v-for="group in permissionGroups" :key="group.name" class="perm-group">
          <div class="perm-group-title">{{ group.name }}</div>
          <el-checkbox-group v-model="selectedPermissions">
            <el-checkbox v-for="item in group.items" :key="item.permCode" :label="item.permCode">
              {{ item.permName }}
            </el-checkbox>
          </el-checkbox-group>
        </div>
        <el-empty v-if="!permissionLoading && permissionGroups.length === 0" description="暂无可分配权限" />
      </div>
      <template #footer>
        <el-button @click="permissionDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="savePermissions">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="menuDialog" title="分配菜单" width="520px">
      <el-tree
        ref="menuTreeRef"
        v-loading="menuLoading"
        :data="menus"
        node-key="id"
        show-checkbox
        check-strictly
        :default-checked-keys="selectedMenuIds"
        :props="{ label: 'menuName', children: 'children' }"
        empty-text="暂无平台菜单"
      />
      <template #footer>
        <el-button @click="menuDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveMenus">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { platformApi, type PermissionItem, type PlatformMenuItem, type PlatformRoleItem } from '@/api'
import { HttpError } from '@/api/http'
import { usePermissionStore } from '@/stores/permission'

interface PermissionGroup {
  name: string
  items: PermissionItem[]
}

const permissionStore = usePermissionStore()
const canManage = permissionStore.hasPerm('platform:role:manage')

const roles = ref<PlatformRoleItem[]>([])
const loading = ref(false)
const error = ref('')

const roleDialog = ref(false)
const editingRoleId = ref('')
const saving = ref(false)
const roleFormRef = ref<FormInstance>()
const roleForm = reactive({
  roleCode: '',
  roleName: '',
  dataScope: 'ALL',
  remark: ''
})

const roleRules: FormRules = {
  roleCode: [{ required: true, message: '请输入角色编码', trigger: 'blur' }],
  roleName: [{ required: true, message: '请输入角色名称', trigger: 'blur' }]
}

const permissionDialog = ref(false)
const permissionLoading = ref(false)
const permissionGroups = ref<PermissionGroup[]>([])
const selectedPermissions = ref<string[]>([])
const activeRole = ref<PlatformRoleItem>()

const menuDialog = ref(false)
const menuLoading = ref(false)
const menus = ref<PlatformMenuItem[]>([])
const selectedMenuIds = ref<string[]>([])
const menuTreeRef = ref()

async function load() {
  loading.value = true
  error.value = ''
  try {
    roles.value = await platformApi.roles()
  } catch (e) {
    roles.value = []
    error.value = e instanceof HttpError ? e.message : '加载平台角色失败'
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingRoleId.value = ''
  Object.assign(roleForm, { roleCode: '', roleName: '', dataScope: 'ALL', remark: '' })
  roleDialog.value = true
}

function openEdit(row: PlatformRoleItem) {
  editingRoleId.value = row.id
  Object.assign(roleForm, {
    roleCode: row.roleCode,
    roleName: row.roleName,
    dataScope: row.dataScope,
    remark: row.remark || ''
  })
  roleDialog.value = true
}

async function saveRole() {
  const valid = await roleFormRef.value?.validate().catch(() => false)
  if (!valid) {
    return
  }
  saving.value = true
  try {
    if (editingRoleId.value) {
      await platformApi.updateRole(editingRoleId.value, {
        roleName: roleForm.roleName,
        dataScope: roleForm.dataScope,
        remark: roleForm.remark
      })
      ElMessage.success('角色已更新')
    } else {
      await platformApi.createRole(roleForm)
      ElMessage.success('角色已创建')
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
    await ElMessageBox.confirm(`确定删除角色「${row.roleName}」？`, '删除角色', { type: 'warning' })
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

async function openPermissions(row: PlatformRoleItem) {
  activeRole.value = row
  selectedPermissions.value = [...row.permissions]
  permissionDialog.value = true
  if (permissionGroups.value.length === 0) {
    await loadPermissionGroups()
  }
}

async function loadPermissionGroups() {
  permissionLoading.value = true
  try {
    const list = await platformApi.permissions('PLATFORM')
    const grouped = new Map<string, PermissionItem[]>()
    for (const item of list) {
      const key = item.permGroup || '未分组'
      if (!grouped.has(key)) {
        grouped.set(key, [])
      }
      grouped.get(key)?.push(item)
    }
    permissionGroups.value = Array.from(grouped.entries()).map(([name, items]) => ({ name, items }))
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '加载权限目录失败')
  } finally {
    permissionLoading.value = false
  }
}

async function savePermissions() {
  if (!activeRole.value) {
    return
  }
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

async function openMenus(row: PlatformRoleItem) {
  activeRole.value = row
  selectedMenuIds.value = [...row.menuIds]
  menuDialog.value = true
  if (menus.value.length === 0) {
    await loadMenus()
  }
  await nextTick()
  menuTreeRef.value?.setCheckedKeys(row.menuIds)
}

async function loadMenus() {
  menuLoading.value = true
  try {
    menus.value = await platformApi.menus()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '加载平台菜单失败')
  } finally {
    menuLoading.value = false
  }
}

async function saveMenus() {
  if (!activeRole.value) {
    return
  }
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
  gap: 12px;
}

.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.page-head h2 {
  margin: 0;
  font-size: 18px;
  color: var(--tc-text);
}

.page-head p {
  margin: 6px 0 0;
  font-size: 12px;
  color: var(--tc-text-muted);
}

.head-actions {
  display: flex;
  gap: 8px;
}

.builtin-tag {
  margin-left: 6px;
}

.locked-hint {
  font-size: 12px;
  color: var(--tc-text-muted);
}

.perm-wrap {
  max-height: 420px;
  overflow-y: auto;
}

.perm-group {
  margin-bottom: 14px;
}

.perm-group-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--tc-text-secondary);
  margin-bottom: 6px;
}
</style>
