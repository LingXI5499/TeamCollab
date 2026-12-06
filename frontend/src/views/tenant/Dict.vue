<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h2>字典维护</h2>
        <p>自定义项目类型、优先级、角色等业务字典</p>
      </div>
      <el-button type="primary" @click="openType()">新增字典</el-button>
    </div>

    <div class="dict-layout">
      <div class="card type-pane" v-loading="loading">
        <div class="pane-title">字典分类</div>
        <div
          v-for="type in types"
          :key="type.id"
          class="type-item"
          :class="{ active: current?.id === type.id }"
          @click="select(type)"
        >
          <div>
            <div class="type-name">{{ type.name }}</div>
            <div class="tiny muted">{{ type.code }}</div>
          </div>
          <el-tag v-if="type.systemFlag" size="small" effect="plain" type="info">系统</el-tag>
        </div>
        <el-empty v-if="!loading && !types.length" description="暂无字典" :image-size="60" />
      </div>

      <div class="card item-pane">
        <div class="flex-between" style="margin-bottom: 14px">
          <div>
            <div class="card-title" style="margin: 0">{{ current?.name || '字典项' }}</div>
            <div class="tiny muted">{{ current ? '维护该字典下的可选项' : '请选择左侧字典分类' }}</div>
          </div>
          <div v-if="current" class="flex-center">
            <el-button @click="openType(current)">编辑字典</el-button>
            <el-button v-if="!current.systemFlag" type="danger" plain @click="removeType">删除字典</el-button>
            <el-button type="primary" @click="openItem()">新增字典项</el-button>
          </div>
        </div>

        <el-table v-if="current" v-loading="itemLoading" :data="items" style="width: 100%">
          <el-table-column prop="label" label="显示名称" min-width="160" />
          <el-table-column prop="value" label="字典值" min-width="140" />
          <el-table-column prop="sort" label="排序" width="80" />
          <el-table-column prop="status" label="状态" width="90">
            <template #default="{ row }">
              <el-tag :type="row.status === 1 ? 'success' : 'info'" effect="light" size="small">
                {{ row.status === 1 ? '启用' : '停用' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="130" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openItem(row)">编辑</el-button>
              <el-button link type="danger" @click="removeItem(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-empty v-else description="请选择字典分类" :image-size="80" />
      </div>
    </div>

    <el-dialog v-model="typeDialog" :title="typeForm.id ? '编辑字典' : '新增字典'" width="460px">
      <el-form :model="typeForm" label-width="80px">
        <el-form-item label="字典编码" :required="!typeForm.id">
          <el-input v-model="typeForm.code" :disabled="!!typeForm.id" placeholder="例如：PROJECT_TYPE" />
        </el-form-item>
        <el-form-item label="字典名称" required>
          <el-input v-model="typeForm.name" placeholder="例如：项目类型" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="typeDialog = false">取消</el-button>
        <el-button type="primary" @click="saveType">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="itemDialog" :title="itemForm.id ? '编辑字典项' : '新增字典项'" width="460px">
      <el-form :model="itemForm" label-width="80px">
        <el-form-item label="显示名称" required>
          <el-input v-model="itemForm.label" placeholder="例如：软件项目" />
        </el-form-item>
        <el-form-item label="字典值" required>
          <el-input v-model="itemForm.value" placeholder="例如：SOFTWARE" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="itemForm.sort" :min="0" style="width: 100%" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="itemForm.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="itemDialog = false">取消</el-button>
        <el-button type="primary" @click="saveItem">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { tenantApi } from '@/api'

const types = ref<any[]>([])
const items = ref<any[]>([])
const current = ref<any>(null)
const loading = ref(false)
const itemLoading = ref(false)
const typeDialog = ref(false)
const itemDialog = ref(false)
const typeForm = reactive<any>({})
const itemForm = reactive<any>({})

const loadTypes = async () => {
  loading.value = true
  try {
    types.value = await tenantApi.dictTypes()
    if (!current.value && types.value.length) {
      await select(types.value[0])
    } else if (current.value) {
      const matched = types.value.find((t: any) => t.id === current.value.id)
      if (matched) current.value = matched
    }
  } finally {
    loading.value = false
  }
}

const loadItems = async () => {
  if (!current.value) return
  itemLoading.value = true
  try {
    items.value = await tenantApi.dictItems({ typeId: current.value.id })
  } finally {
    itemLoading.value = false
  }
}

const select = async (type: any) => {
  current.value = type
  await loadItems()
}

const openType = (row?: any) => {
  Object.assign(typeForm, {
    id: row?.id || null,
    code: row?.code || '',
    name: row?.name || ''
  })
  typeDialog.value = true
}

const saveType = async () => {
  if (!typeForm.name.trim() || (!typeForm.id && !typeForm.code.trim())) {
    ElMessage.warning('请填写字典编码与名称')
    return
  }
  if (typeForm.id) {
    await tenantApi.updateDictType(typeForm.id, typeForm)
  } else {
    await tenantApi.createDictType(typeForm)
  }
  ElMessage.success('字典已保存')
  typeDialog.value = false
  await loadTypes()
  await loadItems()
}

const removeType = async () => {
  await ElMessageBox.confirm(`确定删除字典「${current.value.name}」及其字典项吗？`, '删除字典', { type: 'warning' })
  await tenantApi.deleteDictType(current.value.id)
  ElMessage.success('已删除')
  current.value = null
  items.value = []
  await loadTypes()
}

const openItem = (row?: any) => {
  Object.assign(itemForm, {
    id: row?.id || null,
    typeId: current.value.id,
    label: row?.label || '',
    value: row?.value || '',
    sort: row?.sort ?? items.value.length + 1,
    status: row?.status ?? 1
  })
  itemDialog.value = true
}

const saveItem = async () => {
  if (!itemForm.label.trim() || !itemForm.value.trim()) {
    ElMessage.warning('请填写显示名称与字典值')
    return
  }
  if (itemForm.id) {
    await tenantApi.updateDictItem(itemForm.id, itemForm)
  } else {
    await tenantApi.createDictItem(itemForm)
  }
  ElMessage.success('字典项已保存')
  itemDialog.value = false
  await loadItems()
}

const removeItem = async (row: any) => {
  await ElMessageBox.confirm(`确定删除「${row.label}」吗？`, '删除字典项', { type: 'warning' })
  await tenantApi.deleteDictItem(row.id)
  ElMessage.success('已删除')
  await loadItems()
}

onMounted(loadTypes)
</script>

<style scoped>
.dict-layout {
  display: grid;
  grid-template-columns: 280px 1fr;
  gap: 16px;
  align-items: start;
}
.type-pane {
  padding: 16px;
  min-height: 420px;
}
.pane-title {
  font-size: 15px;
  font-weight: 650;
  margin-bottom: 12px;
}
.type-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px;
  border-radius: 10px;
  cursor: pointer;
  margin-bottom: 4px;
}
.type-item:hover {
  background: #f8fafc;
}
.type-item.active {
  background: #edf3ff;
}
.type-name {
  font-size: 13.5px;
  font-weight: 600;
}
.item-pane {
  padding: 18px;
  min-height: 420px;
}
@media (max-width: 900px) {
  .dict-layout {
    grid-template-columns: 1fr;
  }
}
</style>
