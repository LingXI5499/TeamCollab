<template>
  <div class="catalog-page">
    <header class="page-head">
      <div>
        <h2>权限目录</h2>
        <p>三域权限码的唯一出口，平台域权限可直接维护。</p>
      </div>
      <div class="head-actions">
        <el-radio-group v-model="scopeFilter" size="small" @change="load">
          <el-radio-button label="">全部</el-radio-button>
          <el-radio-button label="PLATFORM">平台</el-radio-button>
          <el-radio-button label="TENANT">团队</el-radio-button>
          <el-radio-button label="PROJECT">项目</el-radio-button>
        </el-radio-group>
        <el-button v-if="canManage" type="primary" @click="openCreate">新增权限</el-button>
      </div>
    </header>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false">
      <template #default>
        <el-button type="primary" link @click="load">重试</el-button>
      </template>
    </el-alert>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="pagedPermissions" empty-text="暂无权限数据" row-key="id">
        <el-table-column prop="permCode" label="权限码" min-width="240" show-overflow-tooltip />
        <el-table-column prop="permName" label="名称" min-width="140" />
        <el-table-column label="归属域" width="100">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">{{ scopeText(row.scope) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="permType" label="类型" width="90" />
        <el-table-column prop="permGroup" label="分组" min-width="120" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 1 ? 'success' : 'info'" effect="plain">
              {{ row.status === 1 ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip />
        <el-table-column v-if="canManage" label="操作" width="90" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div v-if="permissions.length" class="pager">
        <el-pagination
          v-model:current-page="permPage"
          v-model:page-size="permSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="permissions.length"
          layout="total, sizes, prev, pager, next"
          background
        />
      </div>
    </el-card>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑权限' : '新增权限'" width="560px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="92px">
        <el-form-item label="权限码" prop="permCode">
          <el-input v-model="form.permCode" placeholder="如 platform:order:view" :disabled="Boolean(editingId)" />
        </el-form-item>
        <el-form-item label="名称" prop="permName">
          <el-input v-model="form.permName" />
        </el-form-item>
        <el-form-item label="归属域" prop="scope">
          <el-select v-model="form.scope" :disabled="Boolean(editingId)" style="width: 100%">
            <el-option label="平台" value="PLATFORM" />
            <el-option label="团队" value="TENANT" />
            <el-option label="项目" value="PROJECT" />
          </el-select>
        </el-form-item>
        <el-form-item label="类型" prop="permType">
          <el-select v-model="form.permType" style="width: 100%">
            <el-option label="菜单" value="MENU" />
            <el-option label="按钮" value="BUTTON" />
            <el-option label="接口" value="API" />
          </el-select>
        </el-form-item>
        <el-form-item label="分组" prop="permGroup">
          <el-input v-model="form.permGroup" placeholder="如 订单管理" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="备注">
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
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { platformApi, type PermissionItem } from '@/api'
import { HttpError } from '@/api/http'
import { usePermissionStore } from '@/stores/permission'

const permissionStore = usePermissionStore()
const canManage = permissionStore.hasPerm('platform:permission:manage')

const permissions = ref<PermissionItem[]>([])
const loading = ref(false)
const error = ref('')
const scopeFilter = ref('')
const permPage = ref(1)
const permSize = ref(20)
const pagedPermissions = computed(() => {
  const start = (permPage.value - 1) * permSize.value
  return permissions.value.slice(start, start + permSize.value)
})

const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref('')
const formRef = ref<FormInstance>()
const form = reactive({
  permCode: '',
  permName: '',
  scope: 'PLATFORM' as PermissionItem['scope'],
  permType: 'API' as PermissionItem['permType'],
  permGroup: '',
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

function openCreate() {
  editingId.value = ''
  Object.assign(form, {
    permCode: '',
    permName: '',
    scope: 'PLATFORM',
    permType: 'API',
    permGroup: '',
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
  if (!valid) {
    return
  }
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
    ElMessage.error(e instanceof HttpError ? e.message : '保存失败')
  } finally {
    saving.value = false
  }
}

function scopeText(scope: string) {
  if (scope === 'PLATFORM') return '平台'
  if (scope === 'TENANT') return '团队'
  return '项目'
}

onMounted(load)
</script>

<style scoped>
.catalog-page {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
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
  align-items: center;
  gap: 12px;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}
</style>
