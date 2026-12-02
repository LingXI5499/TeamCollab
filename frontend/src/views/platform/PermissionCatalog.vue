<template>
  <div class="catalog-page">
    <header class="page-head">
      <div>
        <h1>权限管理</h1>
        <p class="sub">三域共用一张权限目录；权限码对应后端接口校验，菜单只负责导航可见性。</p>
      </div>
      <div class="head-actions">
        <el-button v-if="canManage" type="primary" @click="openCreate">新增权限</el-button>
      </div>
    </header>

    <section class="panel">
      <div class="toolbar">
        <el-radio-group v-model="scopeFilter" size="small" @change="reload">
          <el-radio-button label="">全部</el-radio-button>
          <el-radio-button label="PLATFORM">平台</el-radio-button>
          <el-radio-button label="TENANT">团队</el-radio-button>
          <el-radio-button label="PROJECT">项目</el-radio-button>
        </el-radio-group>
        <el-input
          v-model="keyword"
          placeholder="搜索权限名称或编码"
          clearable
          class="search"
          @input="reload"
        />
        <span class="toolbar-note">共 {{ filtered.length }} 项</span>
      </div>

      <el-alert v-if="error" :title="error" type="error" show-icon :closable="false" class="page-alert">
        <template #default>
          <el-button type="primary" link @click="load">重试</el-button>
        </template>
      </el-alert>

      <el-table v-loading="loading" :data="pagedPermissions" empty-text="暂无权限数据" row-key="id">
        <el-table-column label="权限" min-width="250">
          <template #default="{ row }">
            <div class="perm-name">{{ row.permName }}</div>
            <span class="perm-code">{{ row.permCode }}</span>
          </template>
        </el-table-column>
        <el-table-column label="归属域" width="96">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">{{ scopeText(row.scope) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="86">
          <template #default="{ row }">{{ typeText(row.permType) }}</template>
        </el-table-column>
        <el-table-column prop="permGroup" label="分组" width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ groupText(row.permGroup) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="88">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 1 ? 'success' : 'info'" effect="plain">
              {{ row.status === 1 ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="说明" min-width="210" show-overflow-tooltip>
          <template #default="{ row }">{{ row.remark || '—' }}</template>
        </el-table-column>
        <el-table-column v-if="canManage" label="操作" width="112" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div v-if="filtered.length" class="pager">
        <el-pagination
          v-model:current-page="permPage"
          v-model:page-size="permSize"
          :page-sizes="[20, 50, 100]"
          :total="filtered.length"
          layout="total, sizes, prev, pager, next"
          background
        />
      </div>
    </section>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑权限' : '新增权限'" width="580px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="92px">
        <el-form-item label="权限码" prop="permCode">
          <el-input
            v-model="form.permCode"
            :disabled="Boolean(editingId)"
            placeholder="如 platform:order:view"
          />
        </el-form-item>
        <el-form-item label="名称" prop="permName">
          <el-input v-model="form.permName" />
        </el-form-item>
        <el-form-item label="归属域" prop="scope">
          <el-select v-model="form.scope" :disabled="Boolean(editingId)" style="width: 100%">
            <el-option label="平台 PLATFORM" value="PLATFORM" />
            <el-option label="团队 TENANT" value="TENANT" />
            <el-option label="项目 PROJECT" value="PROJECT" />
          </el-select>
        </el-form-item>
        <el-form-item label="类型" prop="permType">
          <el-select v-model="form.permType" style="width: 100%">
            <el-option label="菜单 MENU" value="MENU" />
            <el-option label="按钮 BUTTON" value="BUTTON" />
            <el-option label="接口 API" value="API" />
          </el-select>
        </el-form-item>
        <el-form-item label="分组" prop="permGroup">
          <el-input v-model="form.permGroup" placeholder="如 order / rbac / tenant" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="说明">
          <el-input v-model="form.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { platformApi, type PermissionItem } from '@/api'
import { HttpError } from '@/api/http'
import { usePermissionStore } from '@/stores/permission'

const permissionStore = usePermissionStore()
const canManage = computed(() => permissionStore.hasPerm('platform:permission:manage'))

const permissions = ref<PermissionItem[]>([])
const loading = ref(false)
const error = ref('')
const scopeFilter = ref('PLATFORM')
const keyword = ref('')
const permPage = ref(1)
const permSize = ref(20)

const filtered = computed(() => {
  const text = keyword.value.trim().toLowerCase()
  return permissions.value.filter((item) => {
    const scopeMatch = !scopeFilter.value || item.scope === scopeFilter.value
    const textMatch =
      !text ||
      item.permName.toLowerCase().includes(text) ||
      item.permCode.toLowerCase().includes(text) ||
      item.permGroup.toLowerCase().includes(text)
    return scopeMatch && textMatch
  })
})

const pagedPermissions = computed(() => {
  const start = (permPage.value - 1) * permSize.value
  return filtered.value.slice(start, start + permSize.value)
})

const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref('')
const formRef = ref<FormInstance>()
const form = reactive({
  permCode: '',
  permName: '',
  scope: 'PLATFORM' as PermissionItem['scope'],
  permType: 'BUTTON' as PermissionItem['permType'],
  permGroup: 'rbac',
  status: 1,
  remark: ''
})

const rules: FormRules = {
  permCode: [{ required: true, message: '请输入权限码', trigger: 'blur' }],
  permName: [{ required: true, message: '请输入名称', trigger: 'blur' }],
  scope: [{ required: true, message: '请选择归属域', trigger: 'change' }],
  permType: [{ required: true, message: '请选择类型', trigger: 'change' }],
  permGroup: [{ required: true, message: '请输入分组', trigger: 'blur' }]
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    permissions.value = await platformApi.permissions(scopeFilter.value || undefined)
    permPage.value = 1
  } catch (e) {
    permissions.value = []
    error.value = e instanceof HttpError ? e.message : '加载权限目录失败'
  } finally {
    loading.value = false
  }
}

function reload() {
  permPage.value = 1
  void load()
}

function openCreate() {
  editingId.value = ''
  Object.assign(form, {
    permCode: '',
    permName: '',
    scope: 'PLATFORM',
    permType: 'BUTTON',
    permGroup: 'rbac',
    status: 1,
    remark: ''
  })
  dialogVisible.value = true
}

function openEdit(row: PermissionItem) {
  editingId.value = row.id
  Object.assign(form, {
    permCode: row.permCode,
    permName: row.permName,
    scope: row.scope,
    permType: row.permType,
    permGroup: row.permGroup,
    status: row.status,
    remark: row.remark || ''
  })
  dialogVisible.value = true
}

async function save() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    const payload = { ...form }
    if (editingId.value) {
      await platformApi.updatePermission(editingId.value, payload)
      ElMessage.success('权限已更新')
    } else {
      await platformApi.createPermission(payload)
      ElMessage.success('权限已创建')
    }
    dialogVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '保存权限失败')
  } finally {
    saving.value = false
  }
}

async function remove(row: PermissionItem) {
  try {
    await ElMessageBox.confirm(
      `确定删除权限「${row.permName}」？被角色或菜单引用时后端会拒绝删除。`,
      '删除权限',
      { type: 'warning' }
    )
  } catch {
    return
  }
  try {
    await platformApi.deletePermission(row.id)
    ElMessage.success('权限已删除')
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '删除权限失败')
  }
}

function scopeText(scope: string) {
  if (scope === 'PLATFORM') return '平台'
  if (scope === 'TENANT') return '团队'
  return '项目'
}

function typeText(type: string) {
  if (type === 'MENU') return '菜单'
  if (type === 'API') return '接口'
  return '按钮'
}

function groupText(group: string) {
  const labels: Record<string, string> = {
    rbac: '角色与权限',
    tenant: '租户管理',
    billing: '商业与账单',
    support: '客服工单',
    dashboard: '运营看板',
    project: '项目模板',
    audit: '审计'
  }
  return labels[group] || group
}

onMounted(load)
</script>

<style scoped>
.catalog-page {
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
  padding: 0 18px 16px;
  border: 1px solid var(--tc-border);
  border-radius: var(--tc-radius);
  background: var(--tc-surface);
}
.toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 14px 0;
  border-bottom: 1px solid var(--tc-border);
  flex-wrap: wrap;
}
.search {
  width: 230px;
}
.toolbar-note {
  margin-left: auto;
  color: var(--tc-text-muted);
  font-size: 11.5px;
}
.page-alert {
  margin-top: 12px;
}
.perm-name {
  color: var(--tc-text);
  font-size: 13px;
  font-weight: 500;
}
.perm-code {
  display: block;
  margin-top: 2px;
  color: var(--tc-text-muted);
  font-family: var(--tc-font-figure);
  font-size: 10.5px;
}
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}
@media (max-width: 960px) {
  .page-head {
    flex-direction: column;
  }
  .search {
    width: 100%;
  }
  .toolbar-note {
    margin-left: 0;
  }
}
</style>
