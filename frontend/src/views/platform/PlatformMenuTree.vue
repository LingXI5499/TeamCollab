<template>
  <div class="menu-page">
    <header class="page-head">
      <div>
        <h1>菜单管理</h1>
        <p class="sub">平台后台导航树；菜单只控制侧栏可见性，接口安全仍由权限码校验。</p>
      </div>
      <div class="head-actions">
        <el-button :loading="loading" @click="load">刷新</el-button>
        <el-button v-if="canManage" type="primary" @click="openCreate('')">新增一级菜单</el-button>
      </div>
    </header>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false">
      <template #default>
        <el-button type="primary" link @click="load">重试</el-button>
      </template>
    </el-alert>

    <section class="panel">
      <el-table
        v-loading="loading"
        :data="menus"
        row-key="id"
        default-expand-all
        :tree-props="{ children: 'children' }"
        empty-text="暂无平台菜单"
      >
        <el-table-column prop="menuName" label="菜单名称" min-width="180" />
        <el-table-column prop="menuCode" label="菜单编码" min-width="180" show-overflow-tooltip />
        <el-table-column prop="routePath" label="路由地址" min-width="180" show-overflow-tooltip />
        <el-table-column label="绑定权限码" min-width="210" show-overflow-tooltip>
          <template #default="{ row }">{{ row.permCode || '—' }}</template>
        </el-table-column>
        <el-table-column prop="sortNo" label="排序" width="74" align="center" />
        <el-table-column label="可见" width="82">
          <template #default="{ row }">
            <el-tag size="small" :type="row.visible === 1 ? 'success' : 'info'" effect="plain">
              {{ row.visible === 1 ? '显示' : '隐藏' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="canManage" label="操作" width="250" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openCreate(row.id)">加子菜单</el-button>
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link :type="row.visible === 1 ? 'warning' : 'success'" @click="toggleVisible(row)">
              {{ row.visible === 1 ? '隐藏' : '显示' }}
            </el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </section>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑菜单' : '新增菜单'" width="580px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="96px">
        <el-form-item label="上级菜单">
          <el-select v-model="form.parentId" style="width: 100%">
            <el-option label="无（一级菜单）" value="" />
            <el-option v-for="item in parentOptions" :key="item.id" :label="item.label" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="菜单编码" prop="menuCode">
          <el-input v-model="form.menuCode" placeholder="如 platform:roles" />
        </el-form-item>
        <el-form-item label="菜单名称" prop="menuName">
          <el-input v-model="form.menuName" />
        </el-form-item>
        <el-form-item label="路由地址" prop="routePath">
          <el-input v-model="form.routePath" placeholder="如 /platform/roles" />
        </el-form-item>
        <el-form-item label="绑定权限码">
          <el-select
            v-model="form.permCode"
            filterable
            allow-create
            clearable
            placeholder="可选，需为 PLATFORM 域权限码"
            style="width: 100%"
          >
            <el-option v-for="item in platformPermissions" :key="item.permCode" :label="item.permCode" :value="item.permCode" />
          </el-select>
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sortNo" :min="0" :max="9999" />
        </el-form-item>
        <el-form-item label="可见">
          <el-switch v-model="form.visible" :active-value="1" :inactive-value="0" />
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
import { platformApi, type PermissionItem, type PlatformMenuItem } from '@/api'
import { HttpError } from '@/api/http'
import { usePermissionStore } from '@/stores/permission'

const permissionStore = usePermissionStore()
const canManage = computed(() => permissionStore.hasPerm('platform:menu:manage'))

const menus = ref<PlatformMenuItem[]>([])
const platformPermissions = ref<PermissionItem[]>([])
const loading = ref(false)
const error = ref('')

const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref('')
const formRef = ref<FormInstance>()
const form = reactive({
  parentId: '',
  menuCode: '',
  menuName: '',
  routePath: '',
  permCode: '',
  sortNo: 100,
  visible: 1
})

const rules: FormRules = {
  menuCode: [{ required: true, message: '请输入菜单编码', trigger: 'blur' }],
  menuName: [{ required: true, message: '请输入菜单名称', trigger: 'blur' }],
  routePath: [{ required: true, message: '请输入路由地址', trigger: 'blur' }]
}

const parentOptions = computed(() => {
  const result: Array<{ id: string; label: string }> = []
  const walk = (nodes: PlatformMenuItem[], depth: number) => {
    for (const node of nodes) {
      // 编辑时排除自身整棵子树，避免形成环
      if (node.id === editingId.value) continue
      result.push({ id: node.id, label: `${'— '.repeat(depth)}${node.menuName}` })
      walk(node.children || [], depth + 1)
    }
  }
  walk(menus.value, 0)
  return result
})

async function load() {
  loading.value = true
  error.value = ''
  try {
    menus.value = await platformApi.menus()
  } catch (e) {
    menus.value = []
    error.value = e instanceof HttpError ? e.message : '加载平台菜单失败'
  } finally {
    loading.value = false
  }
}

async function loadPlatformPermissions() {
  try {
    platformPermissions.value = await platformApi.permissions('PLATFORM')
  } catch {
    // 权限目录加载失败不阻断菜单编辑，仍可手输权限码
  }
}

function openCreate(parentId: string) {
  editingId.value = ''
  Object.assign(form, {
    parentId,
    menuCode: '',
    menuName: '',
    routePath: '',
    permCode: '',
    sortNo: 100,
    visible: 1
  })
  dialogVisible.value = true
}

function openEdit(row: PlatformMenuItem) {
  editingId.value = row.id
  Object.assign(form, {
    parentId: row.parentId && row.parentId !== '0' ? row.parentId : '',
    menuCode: row.menuCode,
    menuName: row.menuName,
    routePath: row.routePath,
    permCode: row.permCode || '',
    sortNo: row.sortNo,
    visible: row.visible
  })
  dialogVisible.value = true
}

async function save() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    const payload = {
      parentId: form.parentId || '0',
      menuCode: form.menuCode,
      menuName: form.menuName,
      routePath: form.routePath,
      permCode: form.permCode || undefined,
      sortNo: form.sortNo,
      visible: form.visible
    }
    if (editingId.value) {
      await platformApi.updateMenu(editingId.value, payload)
      ElMessage.success('菜单已更新')
    } else {
      await platformApi.createMenu(payload)
      ElMessage.success('菜单已创建')
    }
    dialogVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '保存菜单失败')
  } finally {
    saving.value = false
  }
}

async function toggleVisible(row: PlatformMenuItem) {
  try {
    await platformApi.patchMenu(row.id, { visible: row.visible === 1 ? 0 : 1 })
    ElMessage.success(row.visible === 1 ? '菜单已隐藏' : '菜单已显示')
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '调整显隐失败')
  }
}

async function remove(row: PlatformMenuItem) {
  try {
    await ElMessageBox.confirm(
      `确定删除菜单「${row.menuName}」？删除后会同步解除角色绑定。`,
      '删除菜单',
      { type: 'warning' }
    )
  } catch {
    return
  }
  try {
    await platformApi.deleteMenu(row.id)
    ElMessage.success('菜单已删除')
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '删除菜单失败')
  }
}

onMounted(() => {
  void load()
  void loadPlatformPermissions()
})
</script>

<style scoped>
.menu-page {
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
@media (max-width: 960px) {
  .page-head {
    flex-direction: column;
  }
}
</style>
