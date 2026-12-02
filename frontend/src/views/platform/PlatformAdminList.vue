<template>
  <div class="admin-page">
    <header class="page-head">
      <div>
        <h1>平台账号</h1>
        <p>新建账号默认绑定客服角色，创建后可在「角色」里追加其他平台角色；超管唯一，只能通过「转让超管」变更。</p>
      </div>
      <div class="head-actions">
        <el-button @click="load">刷新</el-button>
        <el-button v-if="canManage" type="primary" @click="openCreate">新建账号</el-button>
      </div>
    </header>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false">
      <template #default>
        <el-button type="primary" link @click="load">重试</el-button>
      </template>
    </el-alert>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="pagedAdmins" empty-text="暂无平台账号" row-key="id">
        <el-table-column prop="username" label="登录名" min-width="130" />
        <el-table-column prop="realName" label="姓名" min-width="110" />
        <el-table-column prop="email" label="邮箱" min-width="180" show-overflow-tooltip />
        <el-table-column prop="phone" label="手机号" min-width="120" />
        <el-table-column label="角色" min-width="200">
          <template #default="{ row }">
            <el-tag
              v-for="name in row.roleNames"
              :key="name"
              size="small"
              effect="plain"
              :type="row.roleCodes.includes('PLATFORM_SUPER_ADMIN') ? 'warning' : 'info'"
              class="role-tag"
            >
              {{ name }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 1 ? 'success' : 'info'" effect="plain">
              {{ row.status === 1 ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="最近登录" min-width="170">
          <template #default="{ row }">{{ formatTime(row.lastLoginAt) }}</template>
        </el-table-column>
        <el-table-column v-if="canManage" label="操作" width="300" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button
              v-if="!isSuper(row)"
              link
              type="primary"
              @click="openRoles(row)"
            >
              角色
            </el-button>
            <el-button
              v-if="!isSuper(row)"
              link
              :type="row.status === 1 ? 'warning' : 'success'"
              @click="toggleStatus(row)"
            >
              {{ row.status === 1 ? '停用' : '启用' }}
            </el-button>
            <el-button
              v-if="!isSuper(row) && row.status === 1"
              link
              type="warning"
              @click="transfer(row)"
            >
              转让超管
            </el-button>
            <span v-if="isSuper(row)" class="locked-hint">超管身份只可转让</span>
          </template>
        </el-table-column>
      </el-table>
      <div v-if="admins.length" class="pager">
        <el-pagination
          v-model:current-page="adminPage"
          v-model:page-size="adminSize"
          :page-sizes="[10, 20, 50]"
          :total="admins.length"
          layout="total, sizes, prev, pager, next"
          background
        />
      </div>
    </el-card>

    <el-dialog v-model="createDialog" title="新建平台账号" width="520px">
      <el-form ref="createFormRef" :model="createForm" :rules="createRules" label-width="92px">
        <el-form-item label="登录名" prop="username">
          <el-input v-model="createForm.username" />
        </el-form-item>
        <el-form-item label="姓名" prop="realName">
          <el-input v-model="createForm.realName" />
        </el-form-item>
        <el-form-item label="初始密码" prop="password">
          <el-input v-model="createForm.password" type="password" show-password placeholder="至少 8 位" />
        </el-form-item>
        <el-form-item label="邮箱">
          <el-input v-model="createForm.email" />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="createForm.phone" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveCreate">创建</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="editDialog" title="编辑账号资料" width="520px">
      <el-form ref="editFormRef" :model="editForm" :rules="editRules" label-width="92px">
        <el-form-item label="姓名" prop="realName">
          <el-input v-model="editForm.realName" />
        </el-form-item>
        <el-form-item label="邮箱">
          <el-input v-model="editForm.email" />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="editForm.phone" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveEdit">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="roleDialog" title="分配角色" width="480px">
      <div v-loading="roleLoading">
        <el-checkbox-group v-model="selectedRoleCodes">
          <el-checkbox v-for="role in assignableRoles" :key="role.roleCode" :label="role.roleCode">
            {{ role.roleName }}
          </el-checkbox>
        </el-checkbox-group>
        <el-empty v-if="!roleLoading && assignableRoles.length === 0" description="暂无可分配角色" />
      </div>
      <template #footer>
        <el-button @click="roleDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveRoles">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { platformApi, type PlatformAdminItem, type PlatformRoleItem } from '@/api'
import { HttpError } from '@/api/http'
import { usePermissionStore } from '@/stores/permission'

const permissionStore = usePermissionStore()
const canManage = permissionStore.hasPerm('platform:admin:manage')

const admins = ref<PlatformAdminItem[]>([])
const loading = ref(false)
const error = ref('')
const adminPage = ref(1)
const adminSize = ref(10)
const pagedAdmins = computed(() => {
  const start = (adminPage.value - 1) * adminSize.value
  return admins.value.slice(start, start + adminSize.value)
})

const createDialog = ref(false)
const saving = ref(false)
const createFormRef = ref<FormInstance>()
const createForm = reactive({
  username: '',
  realName: '',
  password: '',
  email: '',
  phone: ''
})

const createRules: FormRules = {
  username: [{ required: true, message: '请输入登录名', trigger: 'blur' }],
  realName: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  password: [
    { required: true, message: '请输入初始密码', trigger: 'blur' },
    { min: 8, message: '密码至少 8 位', trigger: 'blur' }
  ]
}

const editDialog = ref(false)
const editFormRef = ref<FormInstance>()
const editingId = ref('')
const editForm = reactive({ realName: '', email: '', phone: '' })
const editRules: FormRules = {
  realName: [{ required: true, message: '请输入姓名', trigger: 'blur' }]
}

const roleDialog = ref(false)
const roleLoading = ref(false)
const roles = ref<PlatformRoleItem[]>([])
const selectedRoleCodes = ref<string[]>([])
const activeAdmin = ref<PlatformAdminItem>()

const assignableRoles = computed(() => roles.value.filter((role) => role.roleCode !== 'PLATFORM_SUPER_ADMIN'))

function isSuper(row: PlatformAdminItem) {
  return row.roleCodes.includes('PLATFORM_SUPER_ADMIN')
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    admins.value = await platformApi.admins()
    adminPage.value = 1
  } catch (e) {
    admins.value = []
    error.value = e instanceof HttpError ? e.message : '加载平台账号失败'
  } finally {
    loading.value = false
  }
}

function openCreate() {
  Object.assign(createForm, { username: '', realName: '', password: '', email: '', phone: '' })
  createDialog.value = true
}

async function saveCreate() {
  const valid = await createFormRef.value?.validate().catch(() => false)
  if (!valid) {
    return
  }
  saving.value = true
  try {
    await platformApi.createAdmin({
      username: createForm.username,
      realName: createForm.realName,
      password: createForm.password,
      email: createForm.email || undefined,
      phone: createForm.phone || undefined
    })
    ElMessage.success('账号已创建，默认绑定客服角色')
    createDialog.value = false
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '创建账号失败')
  } finally {
    saving.value = false
  }
}

function openEdit(row: PlatformAdminItem) {
  editingId.value = row.id
  Object.assign(editForm, { realName: row.realName, email: row.email || '', phone: row.phone || '' })
  editDialog.value = true
}

async function saveEdit() {
  const valid = await editFormRef.value?.validate().catch(() => false)
  if (!valid) {
    return
  }
  saving.value = true
  try {
    await platformApi.updateAdmin(editingId.value, {
      realName: editForm.realName,
      email: editForm.email || undefined,
      phone: editForm.phone || undefined
    })
    ElMessage.success('账号资料已更新')
    editDialog.value = false
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '更新账号失败')
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: PlatformAdminItem) {
  const next = row.status === 1 ? 0 : 1
  try {
    await platformApi.updateAdminStatus(row.id, next)
    ElMessage.success(next === 1 ? '账号已启用' : '账号已停用')
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '调整状态失败')
  }
}

async function openRoles(row: PlatformAdminItem) {
  activeAdmin.value = row
  selectedRoleCodes.value = [...row.roleCodes]
  roleDialog.value = true
  if (roles.value.length === 0) {
    roleLoading.value = true
    try {
      roles.value = await platformApi.roles()
    } catch (e) {
      ElMessage.error(e instanceof HttpError ? e.message : '加载角色失败')
    } finally {
      roleLoading.value = false
    }
  }
}

async function saveRoles() {
  if (!activeAdmin.value) {
    return
  }
  saving.value = true
  try {
    await platformApi.assignAdminRoles(activeAdmin.value.id, selectedRoleCodes.value)
    ElMessage.success('角色已保存')
    roleDialog.value = false
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '保存角色失败')
  } finally {
    saving.value = false
  }
}

async function transfer(row: PlatformAdminItem) {
  try {
    await ElMessageBox.confirm(
      `确定将超级管理员身份转让给「${row.realName}」？当前超管将失去该身份。`,
      '转让超管',
      { type: 'warning' }
    )
  } catch {
    return
  }
  try {
    await platformApi.transferSuperAdmin(row.id)
    ElMessage.success('超管身份已转让')
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '转让失败')
  }
}

function formatTime(value?: string) {
  if (!value) {
    return '—'
  }
  return value.replace('T', ' ').slice(0, 19)
}

onMounted(load)
</script>

<style scoped>
.admin-page {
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

.page-head h1 {
  margin: 0;
  font-size: 26px;
  font-weight: 600;
  letter-spacing: -0.02em;
  color: var(--tc-text);
}

.page-head p {
  margin: 7px 0 0;
  font-size: 13px;
  color: var(--tc-text-secondary);
}

.head-actions {
  display: flex;
  gap: 8px;
}

.role-tag {
  margin-right: 6px;
}

.locked-hint {
  font-size: 12px;
  color: var(--tc-text-muted);
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}
</style>
